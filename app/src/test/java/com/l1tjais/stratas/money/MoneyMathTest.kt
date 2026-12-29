package com.l1tjais.stratas.money

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.util.Locale

class MoneyMathTest {
    private fun d(y: Int, m: Int, day: Int) = LocalDate.of(y, m, day)
    private fun monthly(payday: Int, income: Double? = 5000.0, saving: Double? = null, override: LocalDate? = null) =
        Plan(Rhythm.Monthly, payday = payday, income = income, saving = saving, startOverride = override)
    private var n = 0
    private fun spend(day: LocalDate, amt: Double, cat: String = "Food") = Tx("s${n++}", day, TxType.Spend, amt, cat)
    private fun moneyIn(day: LocalDate, amt: Double, toGoal: Double = 0.0) = Tx("i${n++}", day, TxType.In, amt, toGoal = toGoal, goal = if (toGoal > 0) "g" else null)
    private fun save(day: LocalDate, amt: Double) = Tx("v${n++}", day, TxType.Save, amt)

    // ---------- Pay periods ----------

    @Test fun paydayMidMonth() {
        val p = period(monthly(15), d(2026, 12, 29))
        assertEquals(d(2026, 12, 15), p.start)
        assertEquals(d(2027, 1, 15), p.end)
        assertEquals(31, p.days)
    }

    @Test fun paydayIsTodayStartsANewPeriod() {
        val p = period(monthly(15), d(2026, 12, 15))
        assertEquals(d(2026, 12, 15), p.start)
        assertEquals(31, daysLeft(p, d(2026, 12, 15)))
        // The day before payday is the last day of the old one.
        val before = period(monthly(15), d(2026, 12, 14))
        assertEquals(d(2026, 11, 15), before.start)
        assertEquals(1, daysLeft(before, d(2026, 12, 14)))
    }

    @Test fun payday31FallsOnLastDayOfShortMonths() {
        assertEquals(d(2027, 2, 28), paydayIn(d(2027, 2, 1), 31))
        assertEquals(d(2028, 2, 29), paydayIn(d(2028, 2, 1), 31))
        assertEquals(d(2027, 4, 30), paydayIn(d(2027, 4, 1), 31))
        // In February, paid on the 28th; the next pay comes on March 31st.
        val feb = period(monthly(31), d(2027, 3, 1))
        assertEquals(d(2027, 2, 28), feb.start)
        assertEquals(d(2027, 3, 31), feb.end)
        // On Jan 31st itself, a new period runs to Feb 28th.
        val jan = period(monthly(31), d(2027, 1, 31))
        assertEquals(d(2027, 1, 31), jan.start)
        assertEquals(d(2027, 2, 28), jan.end)
        // Jan 30th still belongs to the December period.
        assertEquals(d(2026, 12, 31), period(monthly(31), d(2027, 1, 30)).start)
    }

    @Test fun payday29And30() {
        // Non-leap February: the 29th and 30th both become the 28th.
        assertEquals(d(2027, 2, 28), period(monthly(29), d(2027, 2, 28)).start)
        assertEquals(d(2027, 3, 29), period(monthly(29), d(2027, 2, 28)).end)
        assertEquals(d(2027, 2, 28), period(monthly(30), d(2027, 3, 29)).start)
        assertEquals(d(2027, 3, 30), period(monthly(30), d(2027, 3, 29)).end)
        // Leap year: the 29th is real.
        assertEquals(d(2028, 2, 29), period(monthly(29), d(2028, 3, 1)).start)
        // Every period is between 28 and 31 days long, all year, for every payday.
        for (pd in 1..31) {
            var day = d(2027, 1, 1)
            while (day.year == 2027) {
                val p = period(monthly(pd), day)
                assertTrue("payday $pd on $day", day in p)
                assertTrue("payday $pd on $day: ${p.days}", p.days in 28..31)
                day = day.plusDays(1)
            }
        }
    }

    @Test fun payday1st() {
        val p = period(monthly(1), d(2026, 12, 31))
        assertEquals(d(2026, 12, 1), p.start)
        assertEquals(d(2027, 1, 1), p.end)
        assertEquals(1, daysLeft(p, d(2026, 12, 31)))
    }

    @Test fun weeklyAndTwoWeekly() {
        val anchor = d(2026, 12, 4) // a Friday
        val w = period(Plan(Rhythm.Weekly, anchor = anchor, income = 800.0), d(2026, 12, 29))
        assertEquals(d(2026, 12, 25), w.start)
        assertEquals(d(2027, 1, 1), w.end)
        val two = period(Plan(Rhythm.TwoWeeks, anchor = anchor, income = 1600.0), d(2026, 12, 29))
        assertEquals(d(2026, 12, 18), two.start)
        assertEquals(d(2027, 1, 1), two.end)
        // A payday picked in the future still counts backwards correctly.
        val early = period(Plan(Rhythm.TwoWeeks, anchor = d(2027, 1, 15), income = 1.0), d(2026, 12, 29))
        assertEquals(d(2026, 12, 18), early.start)
    }

    @Test fun noPaydayUsesCalendarMonth() {
        val p = period(Plan(Rhythm.Varies, budget = 3000.0), d(2027, 2, 10))
        assertEquals(d(2027, 2, 1), p.start)
        assertEquals(d(2027, 3, 1), p.end)
        assertFalse(p.payday)
    }

    // ---------- Changing payday in the middle ----------

    @Test fun movingPaydayLaterKeepsTheMoneyFromTheLastRealPayday() {
        // Paid on Dec 15th, then payday changed to the 25th on Dec 20th.
        val p = period(monthly(25, override = d(2026, 12, 15)), d(2026, 12, 20))
        assertEquals(d(2026, 12, 15), p.start)
        assertEquals(d(2026, 12, 25), p.end)
        // Once the new payday comes, the old one no longer matters.
        val next = period(monthly(25, override = d(2026, 12, 15)), d(2026, 12, 26))
        assertEquals(d(2026, 12, 25), next.start)
        assertEquals(d(2027, 1, 25), next.end)
    }

    @Test fun movingPaydayEarlierUsesTheNewPayday() {
        // Paid Nov 25th; on Dec 20th payday becomes the 15th. The 15th has passed, so this period began then.
        val p = period(monthly(15, override = d(2026, 11, 25)), d(2026, 12, 20))
        assertEquals(d(2026, 12, 15), p.start)
        assertEquals(d(2027, 1, 15), p.end)
    }

    @Test fun spendsBeforeTheOverrideDontCount() {
        val plan = monthly(25, income = 3000.0, override = d(2026, 12, 15))
        val s = safeToSpend(plan, emptyList(), listOf(spend(d(2026, 12, 10), 500.0), spend(d(2026, 12, 16), 100.0)), d(2026, 12, 20))!!
        assertEquals(100.0, s.spentBefore, 0.001)
        assertEquals(5, s.daysLeft) // 20th to 24th
        assertEquals(580.0, s.daily, 0.001) // (3000 - 100) / 5
    }

    // ---------- Safe to spend ----------

    @Test fun simpleDailyShare() {
        val today = d(2026, 12, 29)
        val s = safeToSpend(monthly(15, income = 3100.0), emptyList(), emptyList(), today)!!
        assertEquals(17, s.daysLeft) // Dec 29th to Jan 14th
        assertEquals(3100.0 / 17, s.daily, 0.001)
        assertEquals(s.daily, s.leftToday, 0.001)
    }

    @Test fun billsAndSavingComeFirst() {
        val today = d(2026, 12, 15)
        val bills = listOf(
            Bill("r", "Rent", 1200.0, day = 1),
            Bill("p", "Phone", 50.0, day = 20),
            Bill("y", "Insurance", 600.0, Every.Year, day = 10, month = 1),
            Bill("n", "Not this period", 99.0, Every.Year, day = 10, month = 6),
        )
        val s = safeToSpend(monthly(15, income = 5000.0, saving = 500.0), bills, emptyList(), today)!!
        assertEquals(1850.0, s.bills, 0.001)
        assertEquals(3, s.billCount)
        assertEquals(500.0, s.saving, 0.001)
        assertEquals(2650.0, s.pot, 0.001)
        assertEquals(2650.0 / 31, s.daily, 0.001)
    }

    @Test fun spendingTodayDoesntMoveTodaysShareUntilTomorrow() {
        val plan = monthly(1, income = 3000.0)
        val today = d(2027, 1, 1)
        val s = safeToSpend(plan, emptyList(), listOf(spend(today, 200.0)), today)!!
        assertEquals(3000.0 / 31, s.daily, 0.001)
        assertEquals(3000.0 / 31 - 200, s.leftToday, 0.001)
        // Tomorrow, what was spent is shared over the 30 days that are left.
        val t = safeToSpend(plan, emptyList(), listOf(spend(today, 200.0)), today.plusDays(1))!!
        assertEquals(2800.0 / 30, t.daily, 0.001)
    }

    @Test fun overspendingNeverGoesNegative() {
        val plan = monthly(1, income = 1000.0)
        val s = safeToSpend(plan, emptyList(), listOf(spend(d(2027, 1, 2), 1500.0)), d(2027, 1, 10))!!
        assertEquals(0.0, s.daily, 0.001)
        assertTrue(s.usedUp)
        assertEquals(-500.0, s.leftInPeriod, 0.001)
    }

    @Test fun extraMoneyIsSpreadOverTheDaysLeft() {
        val plan = monthly(1, income = 3100.0)
        val today = d(2027, 1, 22) // 10 days left
        val noExtra = safeToSpend(plan, emptyList(), emptyList(), today)!!
        val withExtra = safeToSpend(plan, emptyList(), listOf(moneyIn(today, 400.0, toGoal = 200.0)), today)!!
        assertEquals(200.0, withExtra.extra, 0.001)
        assertEquals(noExtra.daily + 20.0, withExtra.daily, 0.001)
        // Extra money never changes the regular pay.
        assertEquals(3100.0, withExtra.income, 0.001)
    }

    @Test fun extraFromAnEarlierPeriodDoesntCount() {
        val plan = monthly(1, income = 3100.0)
        val s = safeToSpend(plan, emptyList(), listOf(moneyIn(d(2026, 12, 30), 400.0)), d(2027, 1, 5))!!
        assertEquals(0.0, s.extra, 0.001)
    }

    @Test fun puttingAsideMoreThanThePlanLeavesLessToSpend() {
        val plan = monthly(1, income = 3000.0, saving = 300.0)
        val today = d(2027, 1, 1)
        assertEquals(300.0, safeToSpend(plan, emptyList(), listOf(save(today, 100.0)), today)!!.saving, 0.001)
        assertEquals(700.0, safeToSpend(plan, emptyList(), listOf(save(today, 700.0)), today)!!.saving, 0.001)
        // "Not this time": the plan isn't held back.
        assertEquals(0.0, safeToSpend(plan, emptyList(), emptyList(), today, skippedSaving = true)!!.saving, 0.001)
    }

    @Test fun changingIncomeMidMonthUsesTheNewAmount() {
        val today = d(2027, 1, 16)
        val txs = listOf(spend(d(2027, 1, 5), 1000.0))
        val before = safeToSpend(monthly(1, income = 3000.0), emptyList(), txs, today)!!
        val after = safeToSpend(monthly(1, income = 3600.0), emptyList(), txs, today)!!
        assertEquals(2000.0 / 16, before.daily, 0.001)
        assertEquals(2600.0 / 16, after.daily, 0.001)
    }

    @Test fun budgetWithoutIncomeIncludesBills() {
        val plan = Plan(Rhythm.Varies, budget = 2000.0, saving = 500.0)
        val s = safeToSpend(plan, listOf(Bill("r", "Rent", 800.0, day = 3)), emptyList(), d(2027, 2, 1))!!
        assertTrue(s.fromBudget)
        assertEquals(0.0, s.saving, 0.001) // a budget is already what's left after saving
        assertEquals(1200.0, s.pot, 0.001)
        assertEquals(1200.0 / 28, s.daily, 0.001)
    }

    @Test fun weeklyPaySharesMonthlySaving() {
        val plan = Plan(Rhythm.Weekly, anchor = d(2027, 1, 1), income = 700.0, saving = 365.0 / 12 * 4)
        val s = safeToSpend(plan, emptyList(), emptyList(), d(2027, 1, 1))!!
        assertEquals(28.0, s.saving, 0.01) // 4 a day over 7 days
        assertEquals(7, s.daysLeft)
    }

    @Test fun nothingToWorkFrom() {
        assertNull(safeToSpend(Plan(Rhythm.Varies), emptyList(), emptyList(), d(2027, 1, 1)))
        assertNull(safeToSpend(Plan(null), emptyList(), listOf(spend(d(2027, 1, 1), 5.0)), d(2027, 1, 1)))
        // Money that came in is enough to start from.
        val s = safeToSpend(Plan(Rhythm.Varies), emptyList(), listOf(moneyIn(d(2027, 1, 1), 310.0)), d(2027, 1, 1))!!
        assertEquals(10.0, s.daily, 0.001)
        // A monthly rhythm without a payday falls back to the month and the budget.
        assertNull(safeToSpend(Plan(Rhythm.Monthly, income = 1000.0), emptyList(), emptyList(), d(2027, 1, 1)))
    }

    @Test fun futureSpendsAreIgnored() {
        val s = safeToSpend(monthly(1, income = 3100.0), emptyList(), listOf(spend(d(2027, 1, 20), 999.0)), d(2027, 1, 10))!!
        assertEquals(0.0, s.spentBefore + s.spentToday, 0.001)
    }

    // ---------- Bills ----------

    @Test fun billsOnThe31stInShortMonths() {
        val b = Bill("x", "Gym", 30.0, day = 31)
        assertEquals(listOf(d(2027, 2, 28), d(2027, 3, 31), d(2027, 4, 30)), b.dueBetween(d(2027, 2, 1), d(2027, 5, 1)))
        assertEquals(d(2027, 2, 28), b.nextDue(d(2027, 2, 1)))
        val leap = Bill("y", "Domain", 10.0, Every.Year, day = 29, month = 2)
        assertEquals(d(2027, 2, 28), leap.nextDue(d(2027, 1, 1)))
        assertEquals(d(2028, 2, 29), leap.nextDue(d(2027, 3, 1)))
    }

    @Test fun upcomingBillsSoonestFirst() {
        val bills = listOf(Bill("a", "Netflix", 12.0, day = 3), Bill("b", "Rent", 900.0, day = 31))
        val up = upcomingBills(bills, d(2026, 12, 29), 7)
        assertEquals(listOf("Rent", "Netflix"), up.map { it.first.name })
        assertEquals(d(2026, 12, 31), up[0].second)
        assertEquals(d(2027, 1, 3), up[1].second)
    }

    // ---------- Over time ----------

    @Test fun weeksAndMonths() {
        val txs = listOf(spend(d(2026, 12, 28), 10.0), spend(d(2026, 12, 27), 5.0), spend(d(2026, 11, 30), 7.0), moneyIn(d(2026, 12, 28), 99.0))
        val w = weeklySpending(txs, d(2026, 12, 29), 3)
        assertEquals(d(2026, 12, 28), w.last().first) // a Monday
        assertEquals(10.0, w.last().second, 0.001)
        assertEquals(5.0, w[1].second, 0.001)
        val m = monthlySpending(txs, d(2026, 12, 29), 2)
        assertEquals(listOf(7.0, 15.0), m.map { it.second })
        val cats = byCategory(txs + spend(d(2026, 12, 28), 20.0, "Fun"), d(2026, 12, 1), d(2027, 1, 1))
        assertEquals(listOf("Fun" to 20.0, "Food" to 15.0), cats)
    }

    // ---------- Writing and reading amounts ----------

    @Test fun amountsWrittenTheCurrencysWay() {
        val en = Locale.US
        assertEquals("1.200 lei", formatMoney(1200.0, "lei", phone = en))
        assertEquals("$1,200", formatMoney(1200.0, "$", phone = en))
        assertEquals("£1,200", formatMoney(1200.0, "£", phone = en))
        assertEquals("1.200 €", formatMoney(1200.0, "€", phone = en))
        assertEquals("€1,200", formatMoney(1200.0, "€", phone = Locale.forLanguageTag("en-IE")))
        assertEquals("12,50 lei", formatMoney(12.5, "lei", cents = true, phone = en))
        assertEquals("13 lei", formatMoney(12.5, "lei", phone = en))
        assertEquals("12 lei", formatMoney(12.0, "lei", cents = true, phone = en))
        assertEquals("950", formatMoney(950.0, "", phone = en))
        // Spaces between thousands in Polish and Swedish (a non-breaking kind).
        assertEquals("1 200 zł", formatMoney(1200.0, "zł", phone = en).replace('\u00A0', ' ').replace('\u202F', ' '))
        assertEquals("1’200 CHF", formatMoney(1200.0, "CHF", phone = en))
        assertEquals("-$5", formatMoney(-5.0, "$", phone = en))
    }

    @Test fun readingTypedAmounts() {
        assertEquals(12.5, parseAmount("12,50")!!, 0.001)
        assertEquals(12.5, parseAmount("12.5")!!, 0.001)
        assertEquals(1200.0, parseAmount("1.200")!!, 0.001)
        assertEquals(1200.0, parseAmount("1,200")!!, 0.001)
        assertEquals(1200.5, parseAmount("1.200,50")!!, 0.001)
        assertEquals(1200.5, parseAmount("1,200.50")!!, 0.001)
        assertEquals(1200000.0, parseAmount("1.200.000")!!, 0.001)
        assertEquals(1200.0, parseAmount("1 200")!!, 0.001)
        assertEquals(0.5, parseAmount(",5")!!, 0.001)
        assertEquals(45.0, parseAmount("45")!!, 0.001)
        assertNull(parseAmount(""))
        assertNull(parseAmount("abc"))
    }

    @Test fun sliderSteps() {
        assertEquals(50f, niceStep(5000f), 0.001f)
        assertEquals(200f, niceStep(25000f), 0.001f)
        assertEquals(1f, niceStep(50f), 0.001f)
        for (top in listOf(300f, 6000f, 27000f, 1_500_000f)) {
            val stops = top / niceStep(top)
            assertTrue("$top: $stops", stops in 100f..400f)
        }
        assertEquals(4f, currencyScale("zł"), 0.001f)
        assertEquals(1f, currencyScale("€"), 0.001f)
    }
}
