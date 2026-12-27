# BT Keyboard & Mouse

[日本語](README.md) | English

An Android app that turns your phone into a Bluetooth keyboard, mouse (trackpad), gamepad and joystick for your PC. The phone acts as a Bluetooth HID device, so the PC needs no extra software.

## Features

Use the buttons at the top of the screen to switch between Keyboard, Mouse, Both (keyboard and mouse), Gamepad and Joystick. Key layout, scrolling, theme and more can be changed in Settings.

### Keyboard

- JIS and US layouts. The JIS layout includes the 半角/全角, 変換 and 無変換 keys
- Two sizes, selected in Settings
  - 75%: includes the function and arrow keys (no number pad)
  - 60%: leaves out the function keys, arrow keys and others to make each key larger. Type the missing keys with Fn
- Press several keys at once (up to 6 plus modifiers), and hold a key to repeat it
- Tap Shift, Ctrl, Alt or Fn once to apply it to the next key, twice to lock it, and once more to release it
- Shows the PC's Caps Lock state

On the 60% layout, the key labels change as follows while Fn is active.

| Key pressed with Fn | Input |
| --- | --- |
| 1–0 and the two keys to the right | F1–F12 |
| I / J / K / L | ↑ / ← / ↓ / → |
| U / O | Home / End |
| Y / H | PgUp / PgDn |
| N / P / BS | Ins / PrtSc / Del |
| Esc (US layout only) | ` |

### Shortcut bar

Buttons for common actions appear at the top of the keyboard and mouse screens. You can hide the bar in Settings. These are the default buttons. They are shown as symbols, and key combinations you create are shown as text. "Shortcut buttons" in Settings lists each symbol with its name.

| Button | Windows / Linux | Mac |
| --- | --- | --- |
| Undo / Cut / Copy / Paste | Ctrl+Z / X / C / V | Command+Z / X / C / V |
| Switch app | Alt+Tab | Command+Tab |
| Lock | Win+L | Control+Command+Q |
| Previous / Play/Pause / Next | Media keys | Same |
| Mute / Vol − / Vol + | Volume keys | Same |

- The keys stay pressed for as long as you hold the button
- When using a Mac, set "PC type" to "Mac" in Settings
- Add, remove and reorder buttons under "Shortcut buttons" in Settings, up to 16 buttons
- You can also add your own key combinations, such as Ctrl+Shift+T

### Trackpad

Modifiers locked on the keyboard, such as Ctrl, stay active when you switch to the mouse screen, so you can Ctrl+click.

| Gesture | Action |
| --- | --- |
| Move one finger | Move the pointer |
| Tap | Left click |
| Tap with two fingers | Right click |
| Move two fingers | Scroll vertically or horizontally (the content follows your fingers) |
| Tap, then touch again and move | Drag |
| Hold the left button at the bottom and move another finger | Drag |
| Press a button at the bottom | Left, middle or right click |

A three-finger tap also works as a middle click, except on phones such as realme models where the OS uses three-finger gestures for screenshots.

#### Speed

In Settings, you can change the pointer speed, pointer acceleration and scroll speed in steps of 25%. With acceleration at 0%, the pointer moves in proportion to the distance your finger travels, however fast it moves.

#### Scrolling

Each of the following can be turned on in Settings. All are off by default.

| Setting | Effect |
| --- | --- |
| Reverse two-finger vertical scrolling | Reverses the vertical scroll direction |
| Edge scrolling | Slide along the left or right edge to scroll vertically, or along the top or bottom edge to scroll horizontally |
| Circular scrolling | Start drawing a circle from an edge to keep scrolling while you draw. Clockwise scrolls down, counterclockwise scrolls up |
| Reverse vertical edge and circular scrolling | Reverses the vertical direction of the two features above |

- An outline on the trackpad shows the area treated as the edge
- Moving inward from an edge moves the pointer instead of scrolling
- The circle can have any center and size, and may leave the edge partway. Reversing the rotation reverses the scroll direction
- With both edge and circular scrolling on, scrolling continues in the direction you started along the edge, even after you begin to draw a circle

### Keyboard and mouse on one screen

"Both" shows the 60% keyboard and the trackpad together.

- In Settings, set the keyboard position to Left, Right or Split. Split divides the keyboard into two halves with the trackpad between them
- You can also set how much of the width the keyboard takes (50–80%). The width is saved separately for each position
- Hold Ctrl or Shift with one hand while you click or drag with the other

### Gamepad and joystick

The PC sees these as two separate controllers.

| Screen | Controls |
| --- | --- |
| Gamepad | Left and right sticks, D-pad, A / B / X / Y, L1–L3, R1–R3, Select, Start, Home |
| Joystick | Stick, twist, throttle, hat switch, 12 buttons |

- For the sticks and twist, the point you first touch becomes the center, and they return to center when you let go
- The throttle keeps its position when you let go or switch screens
- L2 and R2 are plain buttons that do not detect pressure. Rumble is not supported
- XInput is not supported. To use the gamepad in games that only support XInput, you need a converter such as Steam Input
- Both controllers have the same name and device ID, so some games may treat the joystick as a gamepad too
- On some phones (such as realme models), touching with three or more fingers is taken as the OS screenshot gesture and interrupts input. If this happens, turn off the three-finger screenshot gestures (swipe and hold) in the OS settings

#### Changing the gamepad layout

Under "Gamepad layout" in Settings, you can change the position and size of each stick, the D-pad and each button.

- Tap a control to select it, and drag to move it. It lines up with other controls when their centers are close
- Use "Smaller" and "Larger" to set the size from 50% to 200% of the default
- Where controls overlap, the one shown on top responds
- "Reset" returns every control to its default position and size

### Connection

- Connects to the last PC automatically when the app starts
- If the connection drops because the PC sleeps or the signal is lost, the app tries to reconnect for up to 10 minutes. After that, opening the app starts it again. You can turn this off in Settings
- The app does not reconnect after you tap "Disconnect". If you disconnect from the PC side, it does reconnect; tap "Stop" or "Disconnect" in the app to prevent this
- Tap the PC name at the top left to switch to another paired PC. Only one PC can be connected at a time
- The connection is kept when you switch to other apps. To stop it, tap "Quit" in the notification or remove the app from the recent apps list

### Settings for each PC

The following settings are saved for each PC and switch automatically when you connect. A new PC starts with the settings you were using before.

- Key layout, PC type and shortcut buttons
- Trackpad speed and scrolling settings

All other settings are shared by all PCs.

### Display and vibration

You can change the following in Settings.

- Theme (dark or light)
- Vibration on key press
- Time before the screen dims when idle (30 seconds, 1 minute or 5 minutes). Touching the screen restores the brightness, and that first touch is also sent as input. By default, the screen does not dim

### Display language

The app is shown in Japanese if the phone's language is Japanese, and in English otherwise. On Android 13 or later, you can also change the language of this app alone in the phone's settings. The labels on the keys (such as 変換 and 無変換) are the same in both languages.

## Requirements

- A phone with Android 9 (API 28) or later and the Bluetooth HID device role enabled
- A PC with Bluetooth

Tested with a realme GT 2 Pro (RMX3301, Android 15) and Fedora (BlueZ 5.88, GNOME).

## Getting started

1. Open the app and allow the permissions it asks for (Android 12 or later)
2. Tap "Pair", then add the phone from the PC's Bluetooth settings. Check that both screens show the same number, and accept
3. If it does not connect, tap "Connect" in the app and choose the PC
4. In Settings, set "Key layout" to match the keyboard layout set on the PC

The PC remembers the device information from when it was paired. If you paired the phone before installing the app, or with an older version that had no gamepad or media keys, it may fail to connect or some features may not work. In that case, remove the phone on the PC and pair again with the app open.

On some phones, such as realme models, the app cannot make the phone discoverable. The app shows instructions when this happens; keep the Bluetooth settings screen open and add the phone from the PC.

## Building

You need JDK 17 or later (a JRE is not enough) and the Android SDK (Platform 36).

```sh
export JAVA_HOME=/path/to/jdk
echo "sdk.dir=$HOME/Android/Sdk" > local.properties

./gradlew testDebugUnitTest lintDebug   # tests and lint
./gradlew installDebug                  # install on a phone connected by USB
```

See the [Japanese README](README.md#構成) for the list of source files.

## License

[MIT License](LICENSE). The bundled Gradle Wrapper (`gradlew`, `gradlew.bat`, `gradle/wrapper/`) is covered by the Apache License 2.0.

The symbols on buttons and keys are Google's [Material Symbols](https://github.com/google/material-design-icons) (Apache License 2.0). The full license text is in `app/src/main/assets/licenses/material_symbols.txt`.
