# FoxDash AI

Android prototype for Geometry Dash automation.

## Build

GitHub Actions builds a debug APK on every push to `main`. Download `FoxDash-debug-apk` from the workflow run's Artifacts section.

## Current stage

Version 0.1 provides an AccessibilityService gesture test. Enable FoxDash AI under Android Settings → Accessibility, then use the test button. It does not yet detect obstacles or play Geometry Dash autonomously.

## Permissions

The app requires the user to explicitly enable its Accessibility Service. No root access is used.
