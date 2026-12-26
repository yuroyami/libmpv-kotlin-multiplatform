package io.github.yuroyami.libmpv.sample.shared

import androidx.compose.ui.window.ComposeUIViewController
import platform.UIKit.UIViewController

/** [SampleApp] for the iOS sample. */
public fun sampleViewController(url: String): UIViewController = ComposeUIViewController { SampleApp(url) }
