package pl.lisio.app

import androidx.compose.ui.window.ComposeUIViewController

private val services by lazy { IosServices() }

/** Called from Swift code (iosApp/ContentView.swift). */
@Suppress("FunctionNaming") // the name of a class for Swift
fun MainViewController() = ComposeUIViewController { App(services) }
