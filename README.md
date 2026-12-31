# Universal WiFi Manager (Android starter)

A native Android starter project with a simple dark dashboard. Shows Android-accessible WiFi status, SSID (when permitted), device IP, gateway/router IP, frequency, RSSI/signal level and link speed. It can open the router admin page using the detected gateway, and launch Android WiFi settings.

## Build
1. Install Android Studio (recent stable) and Android SDK Platform 35.
2. Open this folder in Android Studio.
3. Allow Gradle sync to complete.
4. Run on an Android device connected to WiFi.

## Important universal-router limitation
There is no single standard API shared by all router manufacturers. Router password/SSID changes, client blocking/unblocking, guest WiFi, reboot, and connected-device lists require vendor-specific admin APIs, authenticated router pages, or supported protocols. This starter deliberately provides a safe universal fallback (opening the gateway admin page); it does not claim to perform router actions universally.

Android versions also restrict access to certain WiFi fields and MAC addresses. Values may appear unavailable depending on OS version, permissions, and device firmware.
