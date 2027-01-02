#!/usr/bin/env bash
# Debug APK regression guard. A large register count is a risk indicator,
# not an ART limit. Run after D8, since JVM tests never see DEX allocation.
set -euo pipefail

apk=${1:?Supply the debug APK path}
sdk=${ANDROID_HOME:-${ANDROID_SDK_ROOT:?Set ANDROID_HOME or ANDROID_SDK_ROOT}}
dexdump=$(find "$sdk/build-tools" -name dexdump -type f | sort -V | tail -1)
if [[ ! -x "$dexdump" ]]; then
    echo "Missing Android build-tools dexdump" >&2
    exit 1
fi

LC_ALL=C "$dexdump" "$apk" | LC_ALL=C awk -F "'" '
    /Class descriptor  :/ { owner = $2 }
    /name          :/ { method = $2 }
    /registers     :/ && owner ~ /^Lcom\/twinlore\/app\// {
        sub(/^.*: */, "")
        count = $0 + 0
        if (owner == "Lcom/twinlore/app/ui/screens/LibraryScreenKt;" && method == "LibraryScreen") {
            found = count
            print "LibraryScreen uses", count, "DEX registers"
        }
        if (count < 240) next

        # These two existing methods initialized successfully on Android 16.
        # Pin their observed counts so further growth still fails the check.
        limit = 255
        if (owner == "Lcom/twinlore/app/ui/screens/guide/GuideScreenKt;" && method ~ /^GuideScreen-/) limit = 288
        if (owner == "Lcom/twinlore/app/ui/screens/group/PageGroupViewerScreenKt;" && method ~ /^PageGroupViewerScreen-/) limit = 273
        if (count > limit) {
            print "::error::" owner "." method " uses " count " DEX registers (budget " limit "). Extract a non-inline helper."
            failed = 1
        } else if (limit == 255) {
            print "::warning::" owner "." method " uses " count " DEX registers."
        }
    }
    END {
        if (!found) {
            print "::error::Could not read LibraryScreen registers from the debug APK."
            failed = 1
        }
        exit failed
    }
'
