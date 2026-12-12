package com.cartoniq.magnus.ui.tools

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cartoniq.magnus.engine.Fmt
import com.cartoniq.magnus.engine.MathError
import com.cartoniq.magnus.ui.components.BlankInput
import com.cartoniq.magnus.ui.components.F
import com.cartoniq.magnus.ui.components.Hint
import com.cartoniq.magnus.ui.components.KButton
import com.cartoniq.magnus.ui.components.KCard
import com.cartoniq.magnus.ui.components.KField
import com.cartoniq.magnus.ui.components.KStyle
import com.cartoniq.magnus.ui.components.MessageCard
import com.cartoniq.magnus.ui.components.Out
import com.cartoniq.magnus.ui.components.Panel
import com.cartoniq.magnus.ui.components.PickerDialog
import com.cartoniq.magnus.ui.components.TabbedTool
import com.cartoniq.magnus.ui.components.V
import com.cartoniq.magnus.ui.theme.LocalMC
import com.cartoniq.magnus.ui.theme.T
import com.cartoniq.magnus.viewmodel.AppViewModel
import kotlinx.coroutines.delay
import java.time.DayOfWeek
import java.time.Duration
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.Period
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.time.format.DateTimeParseException
import java.time.format.TextStyle
import java.time.temporal.ChronoUnit
import java.time.temporal.IsoFields
import java.util.Locale
import kotlin.math.abs

private val DATE_FMT = DateTimeFormatter.ofPattern("y-M-d")
private val TIME_FMT = DateTimeFormatter.ofPattern("H:mm")
private val DT_FMT = DateTimeFormatter.ofPattern("y-M-d H:mm")
private val PRETTY = DateTimeFormatter.ofPattern("EEEE, d MMMM yyyy", Locale.getDefault())

private fun dateOf(v: V, key: String): LocalDate {
    val t = v.s(key).trim()
    if (t.isEmpty()) throw BlankInput()
    if (t.equals("today", ignoreCase = true)) return LocalDate.now()
    return try { LocalDate.parse(t, DATE_FMT) } catch (e: DateTimeParseException) { throw MathError("Use the form yyyy-mm-dd, like 2026-12-31 (or type today)") }
}

private fun timeOf(v: V, key: String): LocalTime {
    val t = v.s(key).trim()
    if (t.isEmpty()) throw BlankInput()
    return try { LocalTime.parse(t, TIME_FMT) } catch (e: DateTimeParseException) { throw MathError("Use 24-hour time like 09:30 or 17:45") }
}

private fun plural(n: Long, w: String) = "$n $w" + if (n == 1L) "" else "s"

private fun periodText(p: Period): String {
    val parts = ArrayList<String>()
    if (p.years != 0) parts.add(plural(abs(p.years).toLong(), "year"))
    if (p.months != 0) parts.add(plural(abs(p.months).toLong(), "month"))
    if (p.days != 0 || parts.isEmpty()) parts.add(plural(abs(p.days).toLong(), "day"))
    return parts.joinToString(", ")
}

private fun businessDays(from: LocalDate, to: LocalDate): Long {
    var n = 0L
    var d = from
    while (d.isBefore(to)) {
        if (d.dayOfWeek != DayOfWeek.SATURDAY && d.dayOfWeek != DayOfWeek.SUNDAY) n++
        d = d.plusDays(1)
    }
    return n
}

private fun dayName(d: DayOfWeek) = d.getDisplayName(TextStyle.FULL, Locale.getDefault())

private fun hm(minutes: Long): String {
    val m = abs(minutes)
    return (if (minutes < 0) "-" else "") + "${m / 60}h ${m % 60}m"
}

@Composable
fun DateTimeScreen(vm: AppViewModel) {
    val today = LocalDate.now()
    TabbedTool(listOf("Between dates", "Add / subtract", "Age", "Day info", "Countdown", "Time zones", "Hours worked", "Add time"), "datetime") { tab ->
        when (tab) {
            0 -> Panel(
                vm, "datetime-between",
                listOf(F("a", "From", today.toString(), text = true, hint = "yyyy-mm-dd"), F("b", "To", today.plusDays(100).toString(), text = true, hint = "yyyy-mm-dd")),
                { v ->
                    var a = dateOf(v, "a"); var b = dateOf(v, "b")
                    val reversed = b.isBefore(a)
                    if (reversed) { val t = a; a = b; b = t }
                    val days = ChronoUnit.DAYS.between(a, b)
                    val p = Period.between(a, b)
                    val rows = arrayListOf(
                        Out(if (reversed) "Difference (To is before From)" else "Difference", periodText(p), true),
                        Out("Total days", Fmt.money(days.toDouble(), 0)), Out("Weeks and days", "${days / 7} weeks, ${days % 7} days"),
                        Out("Total months", ChronoUnit.MONTHS.between(a, b).toString()), Out("Business days (Mon to Fri)", businessDays(a, b).toString()),
                        Out("Total hours", Fmt.money(days * 24.0, 0)),
                    )
                    rows
                },
                summary = { v -> "${v.s("a")} to ${v.s("b")}" },
                extra = { _, _ -> Hint("The start day is counted, the end day is not. Public holidays aren't included in business days.") },
            )
            1 -> Panel(
                vm, "datetime-add",
                listOf(
                    F("d", "Start date", today.toString(), text = true), F("y", "Years (− to subtract)", "0"), F("m", "Months", "0"), F("w", "Weeks", "0"), F("n", "Days", "30"),
                ),
                { v ->
                    val r = dateOf(v, "d").plusYears(v.int("y").toLong()).plusMonths(v.int("m").toLong()).plusWeeks(v.int("w").toLong()).plusDays(v.int("n").toLong())
                    listOf(
                        Out("New date", r.toString(), true), Out("In words", r.format(PRETTY)),
                        Out("Day of the year", r.dayOfYear.toString()), Out("From today", ChronoUnit.DAYS.between(LocalDate.now(), r).let { if (it == 0L) "today" else if (it > 0) "in $it days" else "${-it} days ago" }),
                    )
                },
                summary = { v -> "${v.s("d")} + ${v.s("y")}y ${v.s("m")}m ${v.s("w")}w ${v.s("n")}d" },
            )
            2 -> Panel(
                vm, "datetime-age",
                listOf(F("b", "Date of birth", "2000-01-15", text = true), F("o", "Age on", "today", text = true)),
                { v ->
                    val birth = dateOf(v, "b"); val on = dateOf(v, "o")
                    if (birth.isAfter(on)) throw MathError("The birth date is after the other date")
                    val p = Period.between(birth, on)
                    var next = birth.withYear(on.year)
                    if (next.isBefore(on)) next = birth.withYear(on.year + 1)
                    val untilNext = ChronoUnit.DAYS.between(on, next)
                    listOf(
                        Out("Age", periodText(p), true), Out("Total days lived", Fmt.money(ChronoUnit.DAYS.between(birth, on).toDouble(), 0)),
                        Out("Total months", ChronoUnit.MONTHS.between(birth, on).toString()), Out("Total weeks", (ChronoUnit.DAYS.between(birth, on) / 7).toString()),
                        Out("Next birthday", if (untilNext == 0L) "Today!" else "${next.format(PRETTY)} (in ${plural(untilNext, "day")})"),
                        Out("Born on a", dayName(birth.dayOfWeek)),
                    )
                },
                summary = { v -> "Age of ${v.s("b")}" },
            )
            3 -> Panel(
                vm, "datetime-info",
                listOf(F("d", "Date", today.toString(), text = true)),
                { v ->
                    val d = dateOf(v, "d")
                    val fromToday = ChronoUnit.DAYS.between(LocalDate.now(), d)
                    listOf(
                        Out("Day of the week", dayName(d.dayOfWeek), true), Out("Full date", d.format(PRETTY)), Out("Day of the year", "${d.dayOfYear} of ${d.lengthOfYear()}"),
                        Out("ISO week number", d.get(IsoFields.WEEK_OF_WEEK_BASED_YEAR).toString()), Out("Quarter", "Q" + d.get(IsoFields.QUARTER_OF_YEAR)),
                        Out("Leap year", if (d.isLeapYear) "Yes" else "No"), Out("Days in this month", d.lengthOfMonth().toString()),
                        Out("Days left this year", (d.lengthOfYear() - d.dayOfYear).toString()),
                        Out("Compared with today", if (fromToday == 0L) "That's today" else if (fromToday > 0) "in ${plural(fromToday, "day")}" else "${plural(-fromToday, "day")} ago"),
                    )
                },
                summary = { v -> "Day info for ${v.s("d")}" },
            )
            4 -> CountdownTab()
            5 -> ZonesTab()
            6 -> Panel(
                vm, "datetime-hours",
                listOf(F("s", "Start time", "09:00", text = true), F("e", "End time", "17:30", text = true), F("b", "Unpaid break", "30", suffix = "minutes"), F("d", "Days per week", "5", optional = true)),
                { v ->
                    val s = timeOf(v, "s"); val e = timeOf(v, "e")
                    var mins = Duration.between(s, e).toMinutes()
                    if (mins <= 0) mins += 24 * 60
                    mins -= v.nonNeg("b").toLong()
                    if (mins < 0) throw MathError("The break is longer than the shift")
                    val rows = arrayListOf(Out("Time worked", hm(mins), true), Out("As decimal hours", Fmt.num(mins / 60.0, 6)))
                    v.dn("d")?.let { rows.add(Out("Per week (${Fmt.num(it, 4)} days)", hm((mins * it).toLong()))) }
                    rows
                },
                summary = { v -> "Hours ${v.s("s")} to ${v.s("e")}" },
                extra = { _, _ -> Hint("If the end time is earlier than the start, it's treated as the next day (a night shift).") },
            )
            else -> Panel(
                vm, "datetime-addtime",
                listOf(F("t", "Start time", "14:45", text = true), F("h", "Hours to add (− to subtract)", "3"), F("m", "Minutes", "30")),
                { v ->
                    val t = timeOf(v, "t").plusHours(v.int("h").toLong()).plusMinutes(v.int("m").toLong())
                    val total = v.int("h") * 60L + v.int("m")
                    val days = Math.floorDiv(timeOf(v, "t").toSecondOfDay() / 60L + total, 24L * 60)
                    listOf(Out("New time", t.format(TIME_FMT.withLocale(Locale.getDefault())).padStart(5, '0'), true), Out("Day shift", if (days == 0L) "same day" else if (days > 0) "$days day(s) later" else "${-days} day(s) earlier"))
                },
                summary = { v -> "${v.s("t")} + ${v.s("h")}h ${v.s("m")}m" },
            )
        }
    }
}

@Composable
private fun CountdownTab() {
    val c = LocalMC.current
    var date by rememberSaveable { mutableStateOf(LocalDate.now().plusDays(30).toString()) }
    var time by rememberSaveable { mutableStateOf("00:00") }
    var now by remember { mutableStateOf(LocalDateTime.now()) }
    LaunchedEffect(Unit) { while (true) { delay(1000); now = LocalDateTime.now() } }

    KCard(Modifier.fillMaxWidth()) {
        KField("Target date", date, { date = it }, keyboard = KeyboardType.Text, hint = "yyyy-mm-dd")
        KField("Target time", time, { time = it }, keyboard = KeyboardType.Text, hint = "HH:mm")
    }
    val target: LocalDateTime? = try { LocalDateTime.of(LocalDate.parse(date.trim(), DATE_FMT), LocalTime.parse(time.trim(), TIME_FMT)) } catch (e: DateTimeParseException) { null }
    if (target == null) { MessageCard("Use yyyy-mm-dd for the date and 24-hour HH:mm for the time."); return }
    val secs = Duration.between(now, target).seconds
    val past = secs < 0
    val s = abs(secs)
    KCard(Modifier.fillMaxWidth(), tint = c.pastel[3]) {
        Text(if (past) "That moment passed" else "Time remaining", style = T.small, color = c.muted)
        Text("${s / 86400}d  ${(s % 86400) / 3600}h  ${(s % 3600) / 60}m  ${s % 60}s", style = T.big.copy(fontSize = 28.sp), color = c.text)
        if (past) Text("${plural(s / 86400, "day")} ago", style = T.body, color = c.muted)
        else Text("About ${Fmt.num(s / 86400.0, 5)} days, or ${Fmt.num(s / 3600.0, 6)} hours", style = T.body, color = c.muted)
    }
}

private val WORLD = listOf("UTC", "America/New_York", "America/Los_Angeles", "Europe/London", "Europe/Paris", "Asia/Dubai", "Asia/Kolkata", "Asia/Singapore", "Asia/Tokyo", "Australia/Sydney")

@Composable
private fun ZonesTab() {
    val c = LocalMC.current
    val sys = ZoneId.systemDefault().id
    var text by rememberSaveable { mutableStateOf(LocalDateTime.now().withSecond(0).withNano(0).format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm"))) }
    var from by rememberSaveable { mutableStateOf(sys) }
    var to by rememberSaveable { mutableStateOf(if (sys == "UTC") "Asia/Kolkata" else "UTC") }
    var picking by remember { mutableStateOf(0) }
    val zones = remember { ZoneId.getAvailableZoneIds().filter { !it.startsWith("Etc/") && !it.startsWith("SystemV/") }.sorted().map { it to it.replace('_', ' ') } }

    KCard(Modifier.fillMaxWidth()) {
        KField("Date and time", text, { text = it }, keyboard = KeyboardType.Text, hint = "yyyy-mm-dd HH:mm")
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Column(Modifier.weight(1f)) { Text("In this zone", style = T.small, color = c.muted); KButton(from.replace('_', ' ') + " ▾", { picking = 1 }, Modifier.fillMaxWidth(), KStyle.Soft) }
            Column(Modifier.weight(1f)) { Text("Convert to", style = T.small, color = c.muted); KButton(to.replace('_', ' ') + " ▾", { picking = 2 }, Modifier.fillMaxWidth(), KStyle.Soft) }
        }
        KButton("⇄  Swap zones", { val t = from; from = to; to = t }, Modifier.fillMaxWidth(), KStyle.Ghost)
    }

    val ldt: LocalDateTime? = try { LocalDateTime.parse(text.trim(), DT_FMT) } catch (e: DateTimeParseException) { null }
    if (ldt == null) { MessageCard("Use the form yyyy-mm-dd HH:mm, like 2026-12-31 18:30."); }
    else {
        val src = ZonedDateTime.of(ldt, ZoneId.of(from))
        val dst = src.withZoneSameInstant(ZoneId.of(to))
        val shown = DateTimeFormatter.ofPattern("EEE, d MMM yyyy  HH:mm")
        KCard(Modifier.fillMaxWidth(), tint = c.pastel[1]) {
            Text(dst.format(shown), style = T.big.copy(fontSize = 24.sp), color = c.text)
            Text("${to.replace('_', ' ')}  (UTC${dst.offset.id.replace("Z", "+00:00")})", style = T.body, color = c.muted)
            val diff = (dst.offset.totalSeconds - src.offset.totalSeconds) / 3600.0
            Text("That's ${Fmt.num(abs(diff), 4)} hours ${if (diff >= 0) "ahead of" else "behind"} ${from.replace('_', ' ')}.", style = T.small, color = c.muted)
        }
        KCard(Modifier.fillMaxWidth()) {
            Text("Same moment around the world", style = T.h2, color = c.text)
            WORLD.forEach { z ->
                val t = src.withZoneSameInstant(ZoneId.of(z))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(z.substringAfter('/').replace('_', ' '), style = T.body, color = c.muted, modifier = Modifier.weight(0.5f))
                    Text(t.format(DateTimeFormatter.ofPattern("EEE HH:mm")), style = T.body, color = c.text, modifier = Modifier.weight(0.5f))
                }
            }
        }
    }
    if (picking != 0) PickerDialog(if (picking == 1) "Time zone of your time" else "Convert to", zones, { id -> if (picking == 1) from = id else to = id }, { picking = 0 })
}
