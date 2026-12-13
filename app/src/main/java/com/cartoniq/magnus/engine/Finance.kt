package com.cartoniq.magnus.engine

import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow

class LoanRow(val period: Int, val principalPaid: Double, val interestPaid: Double, val balance: Double)

object Finance {
    /** Monthly instalment for a loan. [annualPct] is the yearly rate in percent. */
    fun emi(principal: Double, annualPct: Double, months: Int): Double {
        if (principal <= 0 || months <= 0) throw MathError("Amount and term must be above 0")
        val r = annualPct / 1200.0
        if (r == 0.0) return principal / months
        val g = (1 + r).pow(months)
        return principal * r * g / (g - 1)
    }

    /** Year-by-year summary of a loan. */
    fun loanYears(principal: Double, annualPct: Double, months: Int): List<LoanRow> {
        val r = annualPct / 1200.0
        val pay = emi(principal, annualPct, months)
        var bal = principal
        val rows = ArrayList<LoanRow>()
        var pp = 0.0; var ip = 0.0
        for (m in 1..months) {
            val i = bal * r
            val p = min(pay - i, bal)
            bal = max(0.0, bal - p)
            pp += p; ip += i
            if (m % 12 == 0 || m == months) {
                rows.add(LoanRow((m + 11) / 12, pp, ip, bal))
                pp = 0.0; ip = 0.0
            }
        }
        return rows
    }

    /** SIP future value with payments at the start of each month. */
    fun sip(monthly: Double, annualPct: Double, years: Double): Double {
        val n = (years * 12).toInt()
        if (monthly <= 0 || n <= 0) throw MathError("Investment and years must be above 0")
        val i = annualPct / 1200.0
        if (i == 0.0) return monthly * n
        return monthly * (((1 + i).pow(n) - 1) / i) * (1 + i)
    }

    fun compound(principal: Double, annualPct: Double, years: Double, perYear: Int): Double {
        if (perYear <= 0) throw MathError("Compounding periods must be above 0")
        return principal * (1 + annualPct / 100.0 / perYear).pow(perYear * years)
    }

    /** Recurring deposit maturity (quarterly compounding, Indian bank convention). */
    fun recurringDeposit(monthly: Double, annualPct: Double, months: Int): Double {
        val i = annualPct / 400.0
        val n = months / 3.0
        if (i == 0.0) return monthly * months
        return monthly * ((1 + i).pow(n) - 1) / (1 - (1 + i).pow(-1.0 / 3.0))
    }

    fun cagr(start: Double, end: Double, years: Double): Double {
        if (start <= 0 || end <= 0 || years <= 0) throw MathError("Values and years must be above 0")
        return ((end / start).pow(1 / years) - 1) * 100
    }

    class TaxResult(val taxable: Double, val slabTax: Double, val rebateApplied: Boolean, val cess: Double, val total: Double, val rows: List<String>)

    /** Parses "400000:0;800000:5;inf:30" into (upper bound, percent). */
    fun parseSlabs(s: String): List<Pair<Double, Double>> {
        val out = ArrayList<Pair<Double, Double>>()
        for (part in s.split(';', '\n').map { it.trim() }.filter { it.isNotEmpty() }) {
            val kv = part.split(':')
            if (kv.size != 2) throw MathError("Slab '$part' should look like 400000:5")
            val up = if (kv[0].trim().lowercase() in listOf("inf", "∞", "max")) Double.POSITIVE_INFINITY else evaluate(kv[0].trim())
            out.add(up to evaluate(kv[1].trim()))
        }
        if (out.isEmpty()) throw MathError("Add at least one slab")
        if (out.zipWithNext().any { it.first.first >= it.second.first }) throw MathError("Slab limits must go up")
        return out
    }

    fun tax(income: Double, deduction: Double, slabs: List<Pair<Double, Double>>, rebateLimit: Double, cessPct: Double): TaxResult {
        val taxable = max(0.0, income - deduction)
        var prev = 0.0
        var tax = 0.0
        val rows = ArrayList<String>()
        for ((up, pct) in slabs) {
            if (taxable <= prev) break
            val part = min(taxable, up) - prev
            val t = part * pct / 100.0
            tax += t
            val upText = if (up.isInfinite()) "above" else "up to " + Fmt.money(up, 0)
            rows.add("${Fmt.money(prev, 0)} → $upText @ ${Fmt.num(pct, 6)}% = ${Fmt.money(t)}")
            prev = up
        }
        val rebate = taxable <= rebateLimit
        val afterRebate = if (rebate) 0.0 else tax
        val cess = afterRebate * cessPct / 100.0
        return TaxResult(taxable, tax, rebate, cess, afterRebate + cess, rows)
    }
}
