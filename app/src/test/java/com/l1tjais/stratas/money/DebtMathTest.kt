package com.l1tjais.stratas.money

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class DebtMathTest {
    private fun d(y: Int, m: Int, day: Int) = LocalDate.of(y, m, day)
    private val t0 = d(2027, 1, 1)
    private fun debt(id: String, left: Double, apr: Double?, pay: Double?, day: Int? = 10, log: List<DebtEntry> = emptyList(), bill: String? = null) =
        Debt(id, id, Owed.IOwe, left, t0, apr, pay, day, bill, log = log)

    // ---------- One debt ----------

    @Test fun noInterestIsSimpleDivision() {
        val p = payoff(1000.0, null, 100.0)
        assertEquals(10, p.months)
        assertEquals(0.0, p.interest, 0.001)
        assertEquals(100.0, p.lastPayment, 0.001)
    }

    @Test fun lastPaymentIsSmaller() {
        val p = payoff(1050.0, 0.0, 100.0)
        assertEquals(11, p.months)
        assertEquals(50.0, p.lastPayment, 0.001)
    }

    @Test fun interestMakesItLonger() {
        // 10,000 at 12% a year (1% a month), 500 a month: a known loan table gives 23 payments.
        val p = payoff(10_000.0, 12.0, 500.0)
        assertEquals(23, p.months)
        assertTrue(p.interest in 1200.0..1300.0)
        assertTrue(p.lastPayment in 0.01..500.0)
    }

    @Test fun paymentTooSmallForTheInterestNeverEnds() {
        // 1% of 10,000 is 100 a month in interest.
        assertNull(payoff(10_000.0, 12.0, 100.0).months)
        assertNull(payoff(10_000.0, 12.0, 90.0).months)
        assertNotNull(payoff(10_000.0, 12.0, 101.0).months)
        assertNull(payoff(500.0, 0.0, 0.0).months)
    }

    @Test fun alreadyPaid() { assertEquals(0, payoff(0.0, 20.0, 100.0).months) }

    @Test fun regularPaymentTakesInterestFirst() {
        val x = debt("car", 10_000.0, 12.0, 500.0)
        val pay = x.regularPayment(d(2027, 1, 10))
        assertEquals(100.0, pay.interest, 0.001)
        val after = x.copy(log = listOf(pay))
        assertEquals(9600.0, after.left, 0.001) // 10,000 + 100 interest - 500
        assertEquals(400.0, after.paidOff, 0.001)
    }

    @Test fun extraPaymentsAllGoToWhatsLeft() {
        val x = debt("card", 2000.0, 24.0, 100.0, log = listOf(DebtEntry(d(2027, 1, 3), DebtEntryKind.Extra, 300.0)))
        assertEquals(1700.0, x.left, 0.001)
        // Paying more than what's left never goes below zero.
        val y = x.copy(log = x.log + DebtEntry(d(2027, 1, 4), DebtEntryKind.Extra, 5000.0))
        assertEquals(0.0, y.left, 0.001)
        assertTrue(y.done)
        assertEquals(1f, y.fraction, 0.001f)
    }

    @Test fun theLastRegularPaymentIsJustWhatsLeft() {
        val x = debt("phone", 150.0, 12.0, 400.0)
        assertEquals(151.5, x.paymentNow(), 0.001) // 150 + 1.50 interest
        val paid = x.copy(log = listOf(x.regularPayment(d(2027, 1, 10))))
        assertTrue(paid.done)
    }

    @Test fun settingWhatsLeftByHand() {
        val x = debt("loan", 5000.0, 10.0, 200.0, log = listOf(
            DebtEntry(d(2027, 1, 10), DebtEntryKind.Pay, 200.0, 41.67),
            DebtEntry(d(2027, 1, 20), DebtEntryKind.Set, 4900.0),
        ))
        assertEquals(4900.0, x.left, 0.001)
        assertEquals(100.0, x.paidOff, 0.001)
        // A higher number than at the start becomes the new "most".
        val y = x.copy(log = x.log + DebtEntry(d(2027, 1, 21), DebtEntryKind.Set, 6000.0))
        assertEquals(6000.0, y.most, 0.001)
        assertEquals(0f, y.fraction, 0.001f)
    }

    // ---------- Several debts ----------

    private val card = debt("card", 3000.0, 22.0, 120.0)
    private val car = debt("car", 9000.0, 8.0, 300.0)
    private val friend = debt("friend", 800.0, null, 100.0)

    @Test fun ordering() {
        assertEquals(listOf("card", "car", "friend"), ordered(listOf(friend, car, card), Order.Interest).map { it.id })
        assertEquals(listOf("friend", "card", "car"), ordered(listOf(card, car, friend), Order.Smallest).map { it.id })
        assertEquals(Order.Interest, suggestedOrder(listOf(card, car)))
        assertEquals(Order.Smallest, suggestedOrder(listOf(friend, debt("mum", 300.0, null, 50.0))))
        // Money owed to you and finished debts are left out.
        val owedToMe = friend.copy(id = "sam", owed = Owed.OwedToMe)
        val done = car.copy(id = "old", log = listOf(DebtEntry(t0, DebtEntryKind.Set, 0.0)))
        assertEquals(listOf("card", "car", "friend"), ordered(listOf(card, car, friend, owedToMe, done), Order.Interest).map { it.id })
    }

    @Test fun highestInterestFirstCostsLeast() {
        val all = listOf(card, car, friend)
        val interest = planAll(all, Order.Interest, 100.0)
        val smallest = planAll(all, Order.Smallest, 100.0)
        assertNotNull(interest.totalMonths)
        assertNotNull(smallest.totalMonths)
        assertTrue("${interest.interest} vs ${smallest.interest}", interest.interest <= smallest.interest)
        // The smallest debt is gone sooner when it goes first.
        assertTrue(smallest.months["friend"]!! < interest.months["friend"]!!)
    }

    @Test fun paidOffPaymentsRollOver() {
        // Two interest-free debts, 100 a month each. When the small one ends, its 100 joins the big one.
        val a = debt("a", 300.0, null, 100.0)
        val b = debt("b", 1500.0, null, 100.0)
        val plan = planAll(listOf(a, b), Order.Smallest)
        assertEquals(3, plan.months["a"])
        // 300 paid on b by month 3, then 200 a month: 1200 left takes 6 more months.
        assertEquals(9, plan.months["b"])
        assertEquals(9, plan.totalMonths)
        // Without rolling over, b alone would take 15 months.
        assertEquals(15, payoff(1500.0, null, 100.0).months)
    }

    @Test fun extraEachMonthShortensIt() {
        val base = planAll(listOf(card, car), Order.Interest)
        val more = planAll(listOf(card, car), Order.Interest, 200.0)
        assertTrue(more.totalMonths!! < base.totalMonths!!)
        assertTrue(more.interest < base.interest)
    }

    @Test fun neverEndingPlanSaysSo() {
        val stuck = debt("stuck", 10_000.0, 30.0, 100.0) // 250 a month in interest
        val plan = planAll(listOf(stuck), Order.Interest)
        assertNull(plan.totalMonths)
        assertFalse("stuck" in plan.months)
    }

    @Test fun freeByCountsFromTheNextPayment() {
        val x = debt("x", 1000.0, null, 100.0, day = 31)
        assertEquals(d(2027, 1, 31), nextDue(x, d(2027, 1, 15)))
        assertEquals(d(2027, 2, 28), freeBy(x, d(2027, 1, 15), 2))
    }

    // ---------- Safe to spend ----------

    private val plan = Plan(Rhythm.Monthly, payday = 1, income = 3100.0)
    private val jan = Period(d(2027, 1, 1), d(2027, 2, 1), true)

    @Test fun duePaymentsAreSetAsideLikeBills() {
        val x = debt("car", 9000.0, 8.0, 300.0, day = 10)
        assertEquals(300.0 to 1, debtsThisPeriod(listOf(x), jan))
        val s = safeToSpend(plan, emptyList(), emptyList(), d(2027, 1, 1), debts = listOf(x))!!
        assertEquals(300.0, s.debts, 0.001)
        assertEquals(2800.0 / 31, s.daily, 0.001)
    }

    @Test fun markingPaidDoesntCountTwice() {
        val x = debt("car", 9000.0, 8.0, 300.0, day = 10)
        val paid = x.copy(log = listOf(x.regularPayment(d(2027, 1, 10))))
        assertEquals(300.0, debtsThisPeriod(listOf(paid), jan).first, 0.001)
    }

    @Test fun theLastPaymentStaysCountedAfterTheDebtIsGone() {
        val x = debt("phone", 150.0, null, 400.0, day = 10)
        assertEquals(150.0, debtsThisPeriod(listOf(x), jan).first, 0.001)
        val paid = x.copy(log = listOf(x.regularPayment(d(2027, 1, 10))))
        assertTrue(paid.done)
        // It was paid from this month's money, so it still counts this month...
        assertEquals(150.0, debtsThisPeriod(listOf(paid), jan).first, 0.001)
        // ...and nothing next month.
        assertEquals(0.0, debtsThisPeriod(listOf(paid), Period(d(2027, 2, 1), d(2027, 3, 1), true)).first, 0.001)
    }

    @Test fun aDebtAlreadyEnteredAsABillIsCountedOnce() {
        val x = debt("rent", 9000.0, null, 500.0, day = 10, bill = "b1")
        val bills = listOf(Bill("b1", "Loan", 500.0, day = 10))
        assertEquals(0.0, debtsThisPeriod(listOf(x), jan).first, 0.001)
        val s = safeToSpend(plan, bills, emptyList(), d(2027, 1, 1), debts = listOf(x))!!
        assertEquals(500.0, s.bills + s.debts, 0.001)
        // Even after marking it paid.
        val paid = x.copy(log = listOf(x.regularPayment(d(2027, 1, 10))))
        assertEquals(0.0, debtsThisPeriod(listOf(paid), jan).first, 0.001)
    }

    @Test fun extraPaymentsFromPayLowerTodaysNumberButNotFromMoneyIn() {
        val fromPay = debt("card", 3000.0, 22.0, 120.0, day = 10, log = listOf(DebtEntry(d(2027, 1, 5), DebtEntryKind.Extra, 200.0)))
        assertEquals(320.0, debtsThisPeriod(listOf(fromPay), jan).first, 0.001)
        val fromIn = fromPay.copy(log = listOf(DebtEntry(d(2027, 1, 5), DebtEntryKind.Extra, 200.0, fromIn = true)))
        assertEquals(120.0, debtsThisPeriod(listOf(fromIn), jan).first, 0.001)
    }

    @Test fun moneyOwedToYouIsntSetAside() {
        val x = debt("sam", 300.0, null, 50.0).copy(owed = Owed.OwedToMe)
        assertEquals(0.0, debtsThisPeriod(listOf(x), jan).first, 0.001)
    }

    @Test fun dueAndNotYetPaid() {
        val x = debt("car", 9000.0, 8.0, 300.0, day = 10)
        assertNull(duePayment(x, d(2027, 1, 9)))
        assertEquals(d(2027, 1, 10), duePayment(x, d(2027, 1, 10)))
        assertEquals(d(2027, 1, 10), duePayment(x, d(2027, 1, 25)))
        val paid = x.copy(log = listOf(x.regularPayment(d(2027, 1, 8))))
        assertNull(duePayment(paid, d(2027, 1, 12)))
        // Next month it's due again.
        assertEquals(d(2027, 2, 10), duePayment(paid, d(2027, 2, 11)))
    }
}
