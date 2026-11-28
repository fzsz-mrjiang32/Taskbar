## Changelog for Taskbar 6.2.4-rc7

Fixes after rc6 testing — focused on settings that still did not take effect:

- Custom start-button image: the file picker was launched from the Activity, so the result never
  reached the Fragment that imports the image. The picker is now launched from the Fragment and the
  import actually runs.
- Control ball / floating appearance changes now apply through a two-path guarantee: an immediate
  broadcast to the running overlay controller plus a taskbar restart fallback (rc6 used only the
  broadcast, which was lost whenever the controller had not been initialized). Also removed an
  early return that dropped appearance changes when no floating view was attached, and fixed the
  radius override caching that froze the global value and ignored later global changes.
- Start menu no longer blocks touches across the whole screen when the search box is shown: the
  window now carries FLAG_NOT_TOUCH_MODAL so the transparent area passes clicks through.
- Start menu search box alignment fixed: removed the rc3 grid width override that forced the search
  field to 180dp while the grid itself used 240/280/320dp from resources.
- Start menu custom size now sticks: the search-field focus callback no longer resets a
  user-configured height back to the resource default.
- Enable-taskbar switch text shortened to "Start/Stop Taskbar" with a single fixed icon.
- Recent-tasks label is now explicitly "Taskbar" via TaskDescription, instead of an activity class name.

## Changelog for Taskbar 6.2.4-rc6

Fixes for the batch of issues found while testing rc4:

Appearance / UI:
- Floating-widget control-ball radius, corner, shape and edge-handle appearance now refresh live
  via a dedicated broadcast instead of relying on a taskbar restart that often never rebuilt the
  controller. Edge snap handle now has a configurable shape (pill / rounded rectangle / square).
- Numeric appearance settings (control-ball radius, handle size, exposed width) now use a
  draggable SeekBar instead of a raw number-entry dialog.
- Restored the "Start button image" setting to a proper ListPreference — rc4 had downgraded it to
  a plain Preference, which broke the chooser and could throw ClassCastException on generic ROMs.
- The enable-taskbar switch now shows a left-aligned icon + status text and a right-aligned switch,
  and only appears on the main settings screen (hidden on all sub-pages). The overlay-desktop
  entry now uses its own, correctly sized icon instead of reusing the desktop-mode icon.
- Added "Remove widget" to the floating control-ball menu.

Overlay desktop:
- Fixed resize crashes: widget grid spans are now clamped to the desktop grid before building
  GridLayout specs, and the control-ball/resize hot zones no longer share stale touch coordinates.
- Rebuilt desktop items now preserve resize/collapse/pin flags and custom float dimensions, so a
  resized widget keeps its size across restarts instead of reverting to the provider default.
- Floating widgets dragged outside the desktop window no longer snap back when the desktop is
  opened or the widget picker closes; their real on-screen coordinates are preserved.
- New "Widget appearance by category" table: search boxes, media players and other widgets can
  each override the global exposed width and control-ball radius (per-widget-class tuning).

## Changelog for Taskbar 6.2.4-rc5

Final pass on the five leftover desktop-widget items:

- Floating widgets now respect the provider's resizeMode: widgets declared non-resizable no longer
  show resize handles or accept resize gestures (previously the control-ball menu, long-press and
  resize handler all allowed resizing them).
- The floating resize menu now honors the configured control-bar timeout instead of a hardcoded 3s.
- The widget picker now caps its window to 90% width / 80% height so it cannot overflow small or
  large screens, and closing it always restores floating widgets even if the desktop was hidden.
- Desktop date is now independent from the clock: separate show-date toggle, configurable date
  format (short/medium/long/full), live refresh on preference change, and automatic refresh at
  midnight.

## Changelog for Taskbar 6.2.4-rc4

Settings rework and floating-widget polish based on user feedback:

- All overlay-desktop settings now live in a dedicated "Overlay desktop mode" screen on the main
  settings page (same level as Freeform mode), no longer scattered under Advanced features.
- The "Enable taskbar" switch sits at the very top, directly below the toolbar and above General
  settings.
- "About Taskbar" is now a standalone page (not a dialog), holding the copyright notice, credits
  to the original author, the human–AI collaboration note (Andrew M. Pines with workbuddy), and
  both repository links. The "what's new" popup is gone.
- Floating widgets now render with proper padding so rounded widgets (e.g. Firefox search) are no
  longer clipped. The old top control bar is replaced by a configurable control ball (corner,
  radius, color, shape) that moves the widget on drag and opens a four-action menu on long press.
- Floating widgets now snap to the real screen edges (not the overlay-desktop window). The exposed
  edge handle supports configurable color, size and exposed width.
- All appearance options are grouped under the Appearance page into Taskbar / Start menu /
  Overlay desktop categories.

## Changelog for Taskbar 6.2.4-rc3

Settings structure and window interaction refinements on top of rc2:

- The overlay desktop switch is now available directly on the main settings screen, no longer
  buried under Advanced features.
- "About Taskbar" is a standalone entry on the main settings screen. It credits the original
  author and notes that this fork is a human–AI collaboration (Andrew M. Pines with workbuddy),
  with links to both the original and the new repository.
- The "enable taskbar" switch moved to the bottom of the settings screen so it is no longer
  accidentally toggled from the toolbar. Update checking is temporarily disabled.
- Start menu resizing now clamps the menu to the screen, supports edge dragging, and reflows
  rows/columns from the actual size unless the user explicitly forces a row or column count.
- The overlay desktop now has a clear "Done" button and back-key exit from resize mode, a subtle
  scrim and text shadows for readability on transparent backgrounds, and edge snapping that
  follows the overlay desktop window.
- A Google-style Material theme pass across settings, colours and switches.

## Changelog for Taskbar 6.2.4-rc2

Follow-up to rc1 closing the gaps that were still observable on device:

- Firefox web widgets on the overlay desktop no longer jump to the target app on long press.
  The grid widget container (`ResizableWidgetFrame`) used the system 500ms long-press timeout
  with a tiny slop and did not cancel child gestures, so WebView won the race and opened the
  link. It now uses the same early, slop-tolerant long press as the floating window and sends
  `ACTION_CANCEL` to children before showing the menu.
- Desktop background now has a Custom colour option (`#RRGGBB` / `#AARRGGBB`), and choosing a
  wallpaper or colour takes effect immediately on the visible desktop instead of needing a
  restart.
- Every integer preference read now goes through the type-tolerant accessor, so a value that
  was ever stored as a String (older build, restored backup) cannot crash settings.
- The crash report lives only on the main settings screen, and clearing it refreshes the
  summary straight away.

## Changelog for Taskbar 6.2.4-rc1

This release fixes the settings crash that could take the app down while adjusting the floating
widgets, gives the overlay desktop a real wallpaper (solid colour, image or looping video) and a
freeform-friendly window, and stops the taskbar from hiding or bouncing on its own.

### Settings crash on Android 13+

`desktop_widget_bar_timeout` is a list preference, so it is stored as a string, but the code read
it back with `getInt()`. That threw `ClassCastException: String cannot be cast to Integer` inside
`SharedPreferencesImpl.getInt()` as soon as the widget settings dialog loaded. Reads now go through
a compat layer that parses whatever type is on disk (and still honours the default when the value
is garbage) instead of assuming an int.

### Crash report on the main settings page

The crash log moved out of "Advanced" and now sits on the first settings page with a live summary
("Not crashed yet" / last crash time). It is recomputed every time the page is resumed, so a fresh
crash can no longer be reported as "not crashed". The uncaught handler is installed from
`Application.onCreate()`, which covers the main process too, not just the overlay services.

### Overlay desktop appearance and size

- Background: solid colour, image, or a muted looping video (MP4). Picked files are persisted with
  `takePersistableUriPermission` and decoded with subsampling, so a 4K photo does not blow up the heap.
  The player is released when the desktop hides and the bitmap recycled when the image changes.
- The desktop window can be resized instead of always covering the screen. It remembers width,
  height and position, has drag handles on all eight edges, and snaps back to full screen on demand.
- Taskbar and desktop sizing now use `WindowManager.getMaximumWindowMetrics()` rather than the
  activity's current bounds. In freeform mode the old code inherited the small window size and
  rendered both surfaces squashed.

### Taskbar hiding by itself

Three separate defects made the taskbar collapse or bounce without any input:

- Every host rebuild called `toggleTaskbar()`, which flips whatever state the freshly inflated view
  is in and persists the flip. Two rebuilds in a row (rotation, freeform resize, service restart)
  therefore looked like the taskbar hiding and re-appearing by itself. Rebuilds now restore the
  persisted state instead of toggling it.
- The "hide while the keyboard is up" watcher started a new thread on every hide, and
  `Thread#interrupt()` cannot wake `SystemClock.sleep()`, so the old watchers never stopped. Several
  of them then called `tempShowTaskbar()` at once. The watcher is now a single main-thread runnable
  with a generation token, and it needs the position to hold still for two ticks before acting.
- The hide heuristic triggered on a single frame of movement (IME animation, rotation, system bar
  insets). It now requires a sustained offset, ignores sub-2dp jitter, ignores the nav bar's own
  height change, and never runs while the overlay desktop is open.

A visibility gate also de-duplicates repeated show/hide broadcasts and drops opposite flips within
350ms, so a burst of broadcasts can no longer produce a flicker. User taps and explicit broadcasts
bypass the gate.

### Smaller fixes

- Opening the widget picker temporarily hides the taskbar; closing it now brings the taskbar back
  (previously it stayed hidden until something else asked for it).
- Long-press on a floating widget uses a 24dp slop before cancelling, so a slightly shaky finger no
  longer loses the gesture to Firefox/WebView's own long-press handling.

## Changelog for Taskbar 6.2.3

This update turns the overlay desktop into a full launcher-style workspace, fixes two visual
defects in the taskbar UI, and gives the fork its own application ID so it can be installed
alongside the original Taskbar.

### Launcher-style overlay desktop

The app grid is now a real desktop. Apps can be pinned to it from the start menu ("Add to
overlay desktop") or from the app drawer, and Android app widgets can be added from a preview
grid that mirrors the phone launcher's "Add widget" menu. Widgets can be fixed into the grid or
kept as floating windows that can be dragged and snapped to cells; their size is chosen from
the same span presets as the original dashboard, so scaling matches a stock launcher. A drawer
toggle keeps the desktop clean (pinned items only) or shows every app, and the background is
configurable with Dark, Light, Transparent and Blurred options. The grid rows and columns are
user configurable, and the layout is persisted across restarts.

### Side-by-side installation

The application ID is now `org.mrjiang32.farmerbb.taskbar` (paid and Android x86 variants use
the same namespace). Broadcast actions, custom permissions and provider authorities use the
same prefix, so two installed copies no longer react to each other's broadcasts or collide on
provider authorities. The launcher label carries a `(MrJiang32)` suffix. The Java/R package is
unchanged because it is internal to the build. The original support-library package
`com.farmerbb.taskbar.support` is still referenced as an external companion app.

### Floating widget gestures and process survival

Long pressing a floating widget no longer reaches the hosted widget: the shell runs its own
380ms timer, cancels the child gesture when it fires, and then consumes the rest (drag to move,
release to settle). Short taps, scrolling and typing still work as before, and windows can now
be dragged straight from a long press instead of hunting for the handle.

Resizing no longer tells the provider the new size on every frame. Size is reported once on
release, skipped when the change is under 8dp, and clamped so a provider never receives a
zero or negative size — the previous behaviour kept re-inflating RemoteViews and could take
the process down with heavyweight providers. Window operations are wrapped, floating window
geometry is clamped to the display, and crash logs can be copied from advanced settings.

The overlay desktop now collapses itself when another app comes to the foreground, using the
accessibility service when it is on and usage-stats polling otherwise. The accessibility
service config was missing its event types entirely, so it never received anything; it now
subscribes to window state changes only and never reads window content. Shizuku users can
grant overlay, usage access and background-run permissions in one tap from advanced settings.

### New overlay desktop

The widget dashboard has been replaced by an overlay desktop, modelled after open source
launchers: pages of app icons with labels, live search, page indicators and a five slot dock
that can be edited by touching and holding an icon. The desktop is drawn as its own overlay
window which stops just short of the taskbar, so the taskbar stays clickable while the desktop
is open. App widgets, widget hosting and the per-cell "click twice to place a widget" flow are
gone.

### Fixes

* The switch in the app bar no longer uses the theme accent for its checked state. Because the
  accent colour is identical to the app bar colour, an enabled switch looked disabled; the
  switch now uses dedicated high contrast thumb and track tints.

* The taskbar collapse button is a fixed 28dp square in every layout. It previously inherited
  the full taskbar height in horizontal layouts, which stretched it into a narrow bar.

* Vertical taskbars no longer request the horizontal taskbar width, which made the window wider
  than the bar itself.

* App lists refresh automatically when packages are installed, removed or updated.

* The floating taskbar and start menu no longer inherit a fixed 480dp width. The fork had
  replaced upstream's `WRAP_CONTENT` <-> `MATCH_PARENT` switching with a custom size default,
  so on a tablet the collapsed bar and the menu covered about a third of the screen. Sizing is
  back to the upstream content/resource driven behaviour; a custom size is now opt-in.

## Older Changelogs

## Changelog for Taskbar 6.2

This is mostly a behind-the-scenes update, containing the following changes and fixes:

* Many stability fixes for Android 11 and Android 12 devices, as well as Chrome OS devices running ARCVM

* Hide freeform mode settings on most devices running Android 12, where launching freeform apps via Taskbar is non-functional

* Fixed a crash that occurred when using Taskbar's Tasker plugin and a state condition is met

* Hide divider when centering app icons

* Support for enabling additional desktop mode settings via Shizuku

* Themed start button support for Project Sakura PC builds

## Older Changelogs

<details>
<summary>New features in Taskbar 6.1</summary>

### Desktop mode fixes for Android 11

Taskbar's [desktop mode feature](https://www.xda-developers.com/taskbar-samsung-dex-desktop-mode-android-10/) now works much better under Android 11.  Several bugs were fixed in order to make desktop mode a usable experience on Android 11 devices.

There are a couple things to keep in mind, however, when using desktop mode on Android 11:

* The option to hide the navbar has been removed.  This is due to Google's [removal of overscan support](https://www.xda-developers.com/google-confirms-overscan-gone-android-11-crippling-third-party-gesture-apps/) from the Android framework, and unfortunately, nothing can be done about this at the moment.

* Due to changes in how window insets are handled on Android 11, you may experience visual glitches or incorrect placement of Taskbar's UI elements when interacting with text fields while using desktop mode.  To mitigate this, you can temporarily set Taskbar as your input method, which will suppress the on-screen keyboard (IME) for the duration of your desktop mode session.

### Minor visual improvements

When the system tray is enabled, space is no longer taken up for icons that are not currently showing, allowing more space for your recent apps.  Also, the option to center recent app icons now takes into account your device's entire screen width, instead of the width of the recent apps area itself.

On lower resolution devices, the start menu dimensions and font size have been tweaked to make the start menu easier to use.

### Miscellaneous

As usual, bugs have been fixed and top crashes have been dealt with.  Also, German and Chinese translations have been updated, and a Spanish translation has now been added.  Thank you very much to all who have contributed!

</details>

<details>
<summary>New features in Taskbar 6.0</summary>

### Android 10 Desktop Mode support

###### _XDA-Developers article: [Taskbar 6.0 enables a Samsung DeX-like desktop mode experience on some Android 10+ devices](https://www.xda-developers.com/taskbar-samsung-dex-desktop-mode-android-10/)_

Taskbar now has support for Android 10's built-in desktop mode functionality.  You can connect your compatible Android 10+ device to an external display and run apps in resizable windows, with Taskbar's interface running on your external display and your existing launcher still running on your phone.

Desktop mode requires a USB-to-HDMI adapter (or a lapdock), and a compatible device that supports video output.  Additionally, certain settings require granting a special permission via adb.

To get started, open up the Taskbar app and click "Desktop mode".  Then, just tick the checkbox and the app will guide you through the setup process.  For more information, click the (?) icon in the upper-right hand corner of the screen.

### Favorite app shortcuts

You can now launch your favorite apps in a floating window directly from your quick settings drawer (or a home screen shortcut), without needing to keep Taskbar running in the background.  This feature is available on Android 9+ devices.  To get started, simply add one of the new "Launch app" tiles to your quick settings drawer.

The first time you tap the "Launch app" tile, you'll be asked to select an app, choose if you want to launch the app in freeform window mode, and fine-tune the generated icon.  You'll then have a tile in your quick settings drawer with the app's icon and name, ready for you to launch at any time.

You can also choose to put these shortcuts directly on your home screen via the "Launch app" item under Taskbar in your launcher's widgets drawer.

### Backup and restore

Taskbar now allows you to backup and restore your app settings, allowing you to transfer settings more easily between devices, or to keep a copy of your Taskbar settings for archival purposes.  Look for the new "Manage app data" section under "Advanced features" to use the backup and restore functionality.

### System theme support

On Android 9+ devices, Taskbar now respects the system theme setting, automatically switching between light and dark mode along with the rest of the system.  For Android 10 and higher, the "Dark theme" system setting is followed; on Android 9, the "Night mode" developer option is used instead.

### Improved support for Android 11, Android TV, and Chrome OS

Taskbar is now able to launch apps in freeform mode on the Android 11 Developer Preview.

On Android TV 9+ devices like the Nvidia Shield, Taskbar will now guide you to the Android TV settings app for enabling crucial settings like displaying over other apps and usage access.  (Note that Taskbar still needs to be sideloaded on Android TV devices)

Certain app settings that weren't supported on Android TV or Chrome OS were removed on those devices.  The "Replace home screen" feature has also been improved for Chrome OS (though it still can't actually replace your home screen on those devices)

### New and updated translations

A Polish translation has been added, along with updated Chinese and German translations.  Huge thanks to everyone that has contributed to translating the app!

### Miscellaneous features and improvements

A new setting has been added to display a notification count in the status icon area (system tray).  There is also a new option to hide app labels on the start menu and desktop.  Apps that launch in a phone-sized freeform window will now launch in landscape if requested by the app's manifest.

Finally, many bug fixes and under-the-hood improvements have been made, keeping Taskbar well maintained for the future!

</details>

<details>
<summary>New features in Taskbar 5.0</summary>

### Desktop icons

Taskbar now allows you to place icons on your desktop when set as your home screen!

Simply long-press the wallpaper on your home screen to get started.  Select "Add icon to desktop" from the context menu, then select an app from the list to add it to your desktop.

Long-pressing the desktop and selecting "Move icons" will allow you to rearrange your icons.  Press the checkmark button in the lower-right hand corner to lock the desktop back into place.  You can also select "Sort icons by name" to auto-arrange your icons for you.

* PLEASE NOTE: If freeform mode is enabled, desktop icons will only be available if your device is running Android 10 or later.  This is due to technical limitations in how Google has implemented freeform mode on earlier Android versions.

### Status icons & clock on the recent apps tray

Taskbar now includes a status area and clock on the recent apps tray!  Now you can quickly check your battery, network status, and the time and date, all on the corner of your screen.

You can enable this option by going to the "Recent apps" section of Taskbar's settings, and enabling the "Expand area with whitespace" and "Show status icons and clock" options.

Note that this area will not display while Taskbar is in the vertical orientation.

### Custom start button image

You can now customize the start button image beyond the previous "App drawer" and "Taskbar logo" options.  Want to display the Windows logo on your start button instead?  No problem!

Change your start button image by going to the "Appearance" section of Taskbar's settings, and setting the "Start button image" option to "Custom".  The system file picker will appear; just select the image you want to use and you're set!

### Larger start menu on tablets

When the start menu layout is set to "Grid", Taskbar's start menu will now expand to fill either three, four, or five columns, depending on the size of your device's screen, taking better advantage of screen real-estate and helping you locate the apps you want to launch faster.

### New transitions when launching apps

Taskbar will now scale apps onto the screen from their icons as it launches them, for some visual pizazz!

### Better default options

On a fresh Taskbar install, a few of the default settings have now changed.  For example, Taskbar now ships out-of-the-box with a more contrasty color scheme, as well as a faster refresh rate for the recent apps tray.

#### Plus, lots of bug fixes and miscellaneous improvements!
</details>
