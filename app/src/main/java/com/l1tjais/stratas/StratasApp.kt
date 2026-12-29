package com.l1tjais.stratas

import android.app.Application
import com.l1tjais.stratas.learn.LearnWorker
import com.l1tjais.stratas.update.UpdateWorker
import com.l1tjais.stratas.widget.NowWidgets

class StratasApp : Application() {
    override fun onCreate() {
        super.onCreate()
        // Quietly look for new versions in the background a few times a day.
        UpdateWorker.schedule(this)
        // Writes down each day's phone use, so progress can be shown over months.
        LearnWorker.schedule(this)
        // Home and cover screen widgets redraw whenever something changes in Stratas.
        NowWidgets.watch(this)
        // The people who matter, ready for Today, the widgets and the sky.
        com.l1tjais.stratas.data.Circle.get(this)
        // Habits and plans, brought over from before they had their own pages the first time.
        com.l1tjais.stratas.data.Habits.get(this)
        com.l1tjais.stratas.data.Plans.get(this)
        com.l1tjais.stratas.plans.PhoneCalendar.app = this
    }
}
