"""Resolve the Chromium executable for browser tests.

CI runs on Ubuntu and installs Chromium at /usr/bin/chromium. Elsewhere, set
CHROMIUM_EXECUTABLE to a local browser path, or leave it unset to use the
browser Playwright downloads itself.
"""
import os

CI_PATH = "/usr/bin/chromium"


def chromium_executable():
    """Return the executable to launch, or None to use Playwright's bundled one."""
    override = os.getenv("CHROMIUM_EXECUTABLE")
    if override:
        return override
    return CI_PATH if os.path.exists(CI_PATH) else None
