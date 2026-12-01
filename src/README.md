# 通用版 Java 源码（com.ledao.univ）

这是「步道乐跑助手（通用版）」的安卓客户端源码，当前对应 `v5.0.23`。
包名 `com.ledao.univ`，和官方「步道乐跑」（`com.lptiyu.tanke`）可以同机共存。

## 目录

```
java/com/ledao/univ/      主源码（52 个类）
engine/com/ledao/tester/  编译期必须一起编的 13 个类（跑步主循环 / 轨迹 / 步频等在 v1.0.65 基础上复用）
AndroidManifest.xml       清单（minSdk 21 / targetSdk 28 / versionCode 523）
res/                      图标、通知图标、字符串
```

## 编译（不用 Gradle）

流程和原版一致：`aapt2 compile` → `aapt2 link` → `javac --release 11` → `d8 --min-api 21` →
打包 dex → `zipalign` → `apksigner`。需要 Android SDK（build-tools 34+、platform android-34+）和 JDK 17。

要点：

* `R.java` 由 `aapt2 link --java` 生成，把生成目录一起丢给 `javac`。
* `engine/` 下的类一起编（主源码里 `com.ledao.tester.*` 的引用必须能解析）。
* 自己出一版要**换一把你自己的签名密钥**：本仓库不放签名文件，也不放构建脚本（脚本里带口令）。

## 本目录**故意没放**的东西

| 没放 | 原因 |
|---|---|
| `assets/ledao-key.pem`、`ledao-server.p12`、`ledao-ca.*` | App 内本地代理用的自签 CA 私钥，放出去等于把抓包通道的钥匙公开 |
| `assets/pay_qr.png`、`assets/avatars/*`、`assets/markers/*` | 收款码与美术资源，跟编译无关 |
| `build_app5.py`、`*.keystore` | 里面有签名口令；密钥一旦外传，老用户就没法覆盖升级 |
| 统计后端 | 在私有库，见 `stat/DATA.md` 的说法 |

## 许可

Apache-2.0，见仓库根目录 `LICENSE`。仅供个人学习研究，禁止转卖、收费代刷、商用。
