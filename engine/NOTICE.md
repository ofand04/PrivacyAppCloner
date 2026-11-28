# Engine module

This module contains code that is licensed under the Apache License, Version 2.0 (the full text is in `LICENSE` in this
folder). It was modified for this project: packages and identifiers were renamed, the manifest was rewritten (no
permissions, no exported components), the remote log uploader, the native-library injection hook, the root/virtualization
hiding code, the VPN stub registration, the public-storage log writer, the optional splash screen and the Play-services
installer entry points were removed or disabled, and the hidden-API exemption helper was reimplemented.

The prebuilt static library `src/main/cpp/Dobby/*/libdobby.a` is pinned by hash in `SHA256SUMS`. It is the only binary
in the repository and its origin could not be verified from the source tree.
