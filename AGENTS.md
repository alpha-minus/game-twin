# Android CI troubleshooting

Use JDK 17 and the Gradle wrapper. To reproduce a GitHub Actions unit test job,
run `./gradlew --no-daemon --stacktrace -PciTestGroup=remaining :app:testDebugUnitTest`
from the repository root. Substitute `isolated` for the other group.

If `:app:prepareRobolectricSdkJars` fails with HTTP 429 for
`android-all-instrumented`, Maven Central rate-limited the download before
tests ran. Both groups need SDK 33 and 34 jars, including 34 for resource
loading. Gradle stages them in `app/build/robolectric-sdk` for offline tests.
Keep the Gradle cache and the pinned versions in `app/build.gradle.kts`.

The Android workflow retries this failure after 30 and 90 seconds. If it
persists, wait for the rate limit to clear and rerun the failed jobs.
For other errors, inspect the first failing task and its logs. The aggregate
“Android build and tests” check only reports upstream job results.

## Game Twin tutorial videos

For onboarding, Tools previews or video rendering work, start with
[scripts/tour/README.md](scripts/tour/README.md) and its [reference frames](scripts/tour/reference.jpg).
The 1:47 Essentials cut establishes the visual direction. The guide links the capture,
render and release instructions and distinguishes the two rendering paths.
