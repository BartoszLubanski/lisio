package pl.lisio.app

import androidx.compose.ui.window.ComposeUIViewController

private val services by lazy { IosServices() }

/** Wywoływane z kodu Swift (iosApp/ContentView.swift). */
fun MainViewController() = ComposeUIViewController { App(services) }
