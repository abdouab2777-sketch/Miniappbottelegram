package com.yakoub.smartengine

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.rule.ActivityTestRule
import androidx.test.espresso.Espresso.onView
import androidx.test.espresso.assertion.ViewAssertions.matches
import androidx.test.espresso.matcher.ViewMatchers.isDisplayed
import androidx.test.espresso.matcher.ViewMatchers.withText
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class MainActivitySmokeTest {
    @get:Rule val activityRule = ActivityTestRule(MainActivity::class.java)

    @Test fun dashboardDisplaysProductBrandAndBrowserAction() {
        onView(withText("YAKOOB")).check(matches(isDisplayed()))
        onView(withText("Open browser")).check(matches(isDisplayed()))
    }
}
