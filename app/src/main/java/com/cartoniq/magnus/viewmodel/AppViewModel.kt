package com.cartoniq.magnus.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.cartoniq.magnus.data.HistoryItem
import com.cartoniq.magnus.data.Note
import com.cartoniq.magnus.data.Prefs
import com.cartoniq.magnus.data.Store
import com.cartoniq.magnus.engine.AngleMode
import com.cartoniq.magnus.net.Net
import com.cartoniq.magnus.net.NetError
import com.cartoniq.magnus.net.Rates
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

sealed class RatesState {
    object Idle : RatesState()
    object Loading : RatesState()
    class Failed(val message: String) : RatesState()
}

class AppViewModel(app: Application) : AndroidViewModel(app) {
    private val store = Store(app)

    private val _prefs = MutableStateFlow(store.loadPrefs())
    val prefs: StateFlow<Prefs> = _prefs.asStateFlow()

    private val _history = MutableStateFlow(store.loadHistory())
    val history: StateFlow<List<HistoryItem>> = _history.asStateFlow()

    private val _notes = MutableStateFlow(store.loadNotes())
    val notes: StateFlow<List<Note>> = _notes.asStateFlow()

    private val _rates = MutableStateFlow(store.getString("rates")?.let { Rates.fromJson(it) })
    val rates: StateFlow<Rates?> = _rates.asStateFlow()
    private val _ratesState = MutableStateFlow<RatesState>(RatesState.Idle)
    val ratesState: StateFlow<RatesState> = _ratesState.asStateFlow()

    /** Hand-offs between tools, e.g. a scanned equation sent to the solver. Each is consumed once. */
    private val _toSolver = MutableStateFlow<String?>(null)
    val toSolver: StateFlow<String?> = _toSolver.asStateFlow()
    private val _toScientific = MutableStateFlow<String?>(null)
    val toScientific: StateFlow<String?> = _toScientific.asStateFlow()


    val angle: AngleMode get() = if (_prefs.value.degrees) AngleMode.DEG else AngleMode.RAD

    // ---------- settings ----------
    fun updatePrefs(change: (Prefs) -> Prefs) {
        _prefs.update(change)
        val p = _prefs.value
        viewModelScope.launch(Dispatchers.IO) { store.savePrefs(p) }
    }

    fun completeOnboarding() = updatePrefs { it.copy(onboarded = true) }

    fun toggleFavorite(id: String) = updatePrefs { p ->
        p.copy(favorites = if (id in p.favorites) p.favorites - id else p.favorites + id)
    }

    fun noteToolOpened(id: String) = updatePrefs { p -> p.copy(recents = (listOf(id) + p.recents.filter { it != id }).take(6)) }

    // ---------- history ----------
    fun addHistory(tool: String, expr: String, result: String) {
        if (expr.isBlank() || result.isBlank()) return
        _history.update { list ->
            val last = list.firstOrNull()
            if (last != null && last.expr == expr && last.result == result && last.tool == tool) list
            else {
                val merged = listOf(HistoryItem(System.nanoTime(), tool, expr, result, System.currentTimeMillis())) + list
                merged.filter { it.pinned } + merged.filter { !it.pinned }.take(500)
            }
        }
        persistHistory()
    }

    fun deleteHistory(id: Long) { _history.update { l -> l.filter { it.id != id } }; persistHistory() }

    fun togglePin(id: Long) {
        _history.update { l -> l.map { if (it.id == id) HistoryItem(it.id, it.tool, it.expr, it.result, it.time, !it.pinned) else it } }
        persistHistory()
    }

    fun clearHistory(keepPinned: Boolean) {
        _history.update { l -> if (keepPinned) l.filter { it.pinned } else emptyList() }
        persistHistory()
    }

    private fun persistHistory() { val l = _history.value; viewModelScope.launch(Dispatchers.IO) { store.saveHistory(l) } }

    // ---------- notebook ----------
    fun newNote(): Long {
        val n = Note(System.nanoTime(), "Untitled page", "", System.currentTimeMillis())
        _notes.update { listOf(n) + it }
        persistNotes()
        return n.id
    }

    fun saveNote(id: Long, title: String, text: String) {
        _notes.update { l -> l.map { if (it.id == id) Note(id, title.ifBlank { "Untitled page" }, text, System.currentTimeMillis()) else it } }
        persistNotes()
    }

    fun addNoteWithText(title: String, text: String): Long {
        val n = Note(System.nanoTime(), title, text, System.currentTimeMillis())
        _notes.update { listOf(n) + it }
        persistNotes()
        return n.id
    }

    fun deleteNote(id: Long) { _notes.update { l -> l.filter { it.id != id } }; persistNotes() }

    private fun persistNotes() { val l = _notes.value; viewModelScope.launch(Dispatchers.IO) { store.saveNotes(l) } }

    // ---------- hand-offs ----------
    fun sendToSolver(text: String) { _toSolver.value = text }
    fun consumeSolver() { _toSolver.value = null }
    fun sendToScientific(text: String) { _toScientific.value = text }
    fun consumeScientific() { _toScientific.value = null }

    // ---------- currency ----------
    fun refreshRates(force: Boolean) {
        val r = _rates.value
        val fresh = r != null && System.currentTimeMillis() - r.fetchedAt < 6 * 3600_000L
        if (fresh && !force) return
        if (_ratesState.value is RatesState.Loading) return
        _ratesState.value = RatesState.Loading
        viewModelScope.launch {
            try {
                val nr = Net.fetchRates()
                _rates.value = nr
                _ratesState.value = RatesState.Idle
                launch(Dispatchers.IO) { store.putString("rates", nr.toJson()) }
            } catch (e: NetError) {
                _ratesState.value = RatesState.Failed(e.message ?: "Couldn't update the rates")
            }
        }
    }


    // ---------- data ----------
    fun deleteEverything() {
        store.wipeAll()
        // keep "already introduced" so deleting data doesn't force the intro again
        _prefs.value = Prefs(onboarded = true); _history.value = emptyList(); _notes.value = emptyList()
        val fresh = _prefs.value
        viewModelScope.launch(Dispatchers.IO) { store.savePrefs(fresh) }
        _rates.value = null; _toSolver.value = null; _toScientific.value = null
    }
}
