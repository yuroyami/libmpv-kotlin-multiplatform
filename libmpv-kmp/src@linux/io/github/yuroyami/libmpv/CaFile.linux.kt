package io.github.yuroyami.libmpv

import platform.posix.R_OK
import platform.posix.access

/** The CA list of the system, at the path of each family of distributions. Only root can write these files. */
private val systemCaFiles = listOf(
    "/etc/ssl/certs/ca-certificates.crt", // Debian, Ubuntu, Arch, Alpine
    "/etc/pki/tls/certs/ca-bundle.crt", // Fedora, RHEL
    "/etc/ssl/ca-bundle.pem", // openSUSE
    "/etc/ssl/cert.pem",
)

internal actual val caFile: String? by lazy { systemCaFiles.firstOrNull { access(it, R_OK) == 0 } }
