package pl.lisio.app

import androidx.compose.ui.window.ComposeUIViewController

private val services by lazy { IosServices() }

/** Called from Swift code (iosApp/ContentView.swift). */
fun MainViewController() = ComposeUIViewController { App(services) }
