# Shortcuts / 快捷方式

Android 桌面小部件与启动器，把常用的支付/扫码入口做成一排快捷图标。

- 包名：`com.g.notespays`
- 版本：1.0
- 语言：简体中文 / English（跟随系统语言）

## 功能

- 桌面小部件（每排 5 个，最多 2 排）：微信付款码、微信扫一扫、支付宝付款码、支付宝扫一扫、支付宝乘车码
- 图标取自各 App 的桌面快捷方式（非 App Logo）
- 在 App 内可长按拖动排序；双击图标显示 `×` 可删除（内置按钮可一键恢复）
- 「添加 App 快捷方式」：通过 `dumpsys shortcut`（需 Root / KernelSU 授权）读取任意已安装 App 公开的快捷方式，支持搜索、按应用分区、缓存列表与手动刷新
- 点击小部件图标直接调起对应快捷方式

## 目录结构

```
src/com/g/notespays/
  MainActivity.java            主界面：启动按钮、排序、增删
  PayWidgetProvider.java       小部件 RemoteViews 构建、顺序与自定义快捷方式存储
  PayLaunchActivity.java       透明 Activity，负责调起各支付/自定义快捷方式
  ShortcutPickerActivity.java  读取系统快捷方式、搜索、按应用分区、缓存
res/                           布局、图标（自适应图标）、中英文文案
```

## 构建

本项目未使用 Gradle，使用 Android SDK build-tools 手工打包（示例路径按需替换）：

```bash
aapt2 compile --dir res -o build/res.zip
aapt2 link -I $ANDROID_JAR --manifest AndroidManifest.xml -o build/base.apk \
  build/res.zip --java build/gen --min-sdk-version 30 --target-sdk-version 37
javac -source 8 -target 8 -encoding UTF-8 -classpath $ANDROID_JAR \
  -d build/classes $(find src build/gen -name '*.java')
d8 --lib $ANDROID_JAR --output build/dex $(find build/classes -name '*.class')
(cd build/dex && zip -q ../base.apk classes.dex)
zipalign -f 4 build/base.apk build/aligned.apk
apksigner sign --ks debug.jks --ks-key-alias debugkey --ks-pass pass:android \
  --key-pass pass:android --out NotesPayWidget.apk build/aligned.apk
```

`debug.jks` 为调试签名证书（alias `debugkey`，密码 `android`）。

## 说明

- 微信使用官方 `ShortCutDispatchAction` 快捷方式入口，无需无障碍
- 支付宝使用官方 scheme：`alipays://platformapi/startapp?appId=...`
- 读取系统快捷方式列表需要 Root（KernelSU 弹窗请允许）
