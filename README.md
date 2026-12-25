# BTキーボード＆マウス

Androidスマホを、PC用のBluetoothキーボードとマウス（トラックパッド）として使うアプリです。スマホがBluetooth HIDデバイスとして動作するため、PC側に専用ソフトは要りません。

## 機能

### キーボード

- JIS / US配列（テンキーなし）。ファンクションキーと矢印キーを含み、JISでは半角/全角、変換、無変換も使用可能
- 複数キーの同時押し（修飾キーのほかに6キーまで）と、長押しによる連続入力
- Shift / Ctrl / Altは、1回タップすると次の1キーに適用、2回タップすると固定、もう一度タップすると解除
- PCのCaps Lockの状態を表示

### トラックパッド

上部の「マウス」「キーボード」ボタンで画面を切り替えます。固定したCtrlなどは切り替えても有効なため、Ctrl+クリックもできます。

| 操作 | 動作 |
| --- | --- |
| 1本指で動かす | ポインターの移動 |
| タップ | 左クリック |
| 2本指でタップ | 右クリック |
| 2本指で動かす | 縦・横のスクロール（画面の内容が指についてくる向き） |
| タップした直後にもう一度触れて動かす | ドラッグ |
| 画面下の左ボタンを押したまま、別の指で動かす | ドラッグ |
| 画面下の各ボタンを押す | 左・中・右クリック |

3本指のタップでも中クリックできます。ただし、realmeなど3本指の操作をOSがスクリーンショットに使う機種では反応しません。

### 接続

- 起動時に、前回接続したPCへ自動で接続
- 他のアプリに切り替えても接続を維持。通知の「終了」を押すか、最近使ったアプリの一覧から消すと停止

## 動作条件

- Android 9（API 28）以降で、BluetoothのHIDデバイス機能が有効な端末
- Bluetoothに対応したPC

動作を確認した環境は、realme GT 2 Pro（RMX3301、Android 15）とFedora（BlueZ 5.88、GNOME）の組み合わせです。

## 使い方

1. アプリを起動し、権限を求められたら許可する（Android 12以降）
2. 「ペアリング」を押し、PCのBluetooth設定からスマホを追加する。両方の画面に同じ番号が表示されていることを確認して承認する
3. 接続されない場合は、アプリの「接続」からPCを選ぶ
4. 右上の「JIS」「US」を、PC側のキーボード配列の設定に合わせる

PCはペアリングしたときの機器情報を記憶します。アプリを入れる前や、マウス機能のない版でペアリングしたPCでは、接続できない、またはマウスが使えないことがあります。その場合は、PC側でスマホの登録を削除し、アプリを起動した状態でペアリングし直してください。

realmeなど一部の機種では、アプリからスマホを検出可能な状態にできません。その場合は案内が表示されるので、Bluetooth設定の画面を開いたままPCから追加してください。

## ビルド

JDK 17以降（JREのみでは不可）とAndroid SDK（Platform 36）が必要です。

```sh
export JAVA_HOME=/path/to/jdk
echo "sdk.dir=$HOME/Android/Sdk" > local.properties

./gradlew testDebugUnitTest lintDebug   # テストとlint
./gradlew installDebug                  # USB接続した実機にインストール
```

## 構成

| ファイル | 役割 |
| --- | --- |
| `KeyboardReport.kt`、`MouseReport.kt` | HIDレポートの形式と記述子 |
| `KeyboardState.kt` | キーの押下状態とレポートの生成 |
| `KeyLayout.kt` | JIS / US配列とHID Usageの対応 |
| `KeyboardView.kt` | キーボードの描画とタッチ処理 |
| `TrackpadGestures.kt` | 指の動きからマウス操作への変換 |
| `TrackpadView.kt` | トラックパッドの描画とタッチ処理 |
| `ViewUtils.kt` | 画面部品で共通の色と処理 |
| `HidDevice.kt` | HIDデバイスの登録、接続、送信 |
| `HidService.kt` | 接続を維持するフォアグラウンドサービス |
| `App.kt` | 画面とサービスで共有するオブジェクトの保持 |
| `MainActivity.kt` | 画面、権限、ペアリングの案内 |

## ライセンス

[MIT License](LICENSE)です。ただし、同梱のGradle Wrapper（`gradlew`、`gradlew.bat`、`gradle/wrapper/`）にはApache License 2.0が適用されます。
