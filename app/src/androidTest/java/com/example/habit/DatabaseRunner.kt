package com.example.habit

import android.app.Activity
import android.app.Instrumentation
import android.os.Bundle
import org.junit.runner.JUnitCore
import org.junit.runners.BlockJUnit4ClassRunner

class DatabaseRunner : Instrumentation() {
    private var dashboardOnly = false
    private var dataOnly = false
    override fun onCreate(arguments: Bundle?) {
        super.onCreate(arguments)
        dashboardOnly = arguments?.getString("dashboardOnly") == "true"
        dataOnly = arguments?.getString("dataOnly") == "true"
        start()
    }

    override fun onStart() {
        val runner = object : BlockJUnit4ClassRunner(DatabaseTest::class.java) {
            override fun createTest(): Any = DatabaseTest().also {
                it.context = targetContext
                it.instrumentation = this@DatabaseRunner
                it.assets = this@DatabaseRunner.context.assets
            }
        }
        if (dataOnly) runner.filter(object : org.junit.runner.manipulation.Filter() {
            override fun shouldRun(description: org.junit.runner.Description) =
                description.methodName !in setOf("healthLight","healthDark","lightHeatmap","darkHeatmap")
            override fun describe() = "Nonvisual database tests"
        })
        if (dashboardOnly) runner.filter(object : org.junit.runner.manipulation.Filter() {
            override fun shouldRun(description: org.junit.runner.Description) =
                description.methodName in setOf("healthLight", "healthDark")
            override fun describe() = "Health dashboard screenshots"
        })
        val result = JUnitCore().run(runner)
        val output = Bundle().apply {
            putString("stream", if (result.wasSuccessful()) "OK (${result.runCount} tests)"
                else result.failures.joinToString("\n") { it.trace })
        }
        finish(if (result.wasSuccessful()) Activity.RESULT_OK else Activity.RESULT_CANCELED, output)
    }
}
