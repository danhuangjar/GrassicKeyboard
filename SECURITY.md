# SECURITY.md — Grassic Keyboard

本文记录一次签名密钥泄露事件、处置方式，以及后续发版必须遵守的安全约定。

## 1. 事件：发布签名密钥已泄露（已确认）

- 仓库 `github.com/danhuangjar/GrassicKeyboard` 为 **public**。
- 泄露提交 `4a75cd7`（feat: 纯净版 v0.1.0）同时包含了：
  - `build.sh` 中的**明文 keystore 口令**（此处不复述该口令值，已视为作废）；
  - **`GrassicKeyboard.keystore` 私钥二进制本体**（blob `f896903638ff031eb002f1d1016d92cf831fadf1`，2746 字节）。
- 该提交已推送并存在于 `origin/main`，且被**所有发布 tag 包含**：`v0.1.0`、`v0.1.1`、`v0.2.0`、`v0.2.2`。
- 后续提交 `04d2dc5` 只是把这些文件从当前 HEAD 的树里删除，**历史和 tag 里的对象依旧可取回**。

**结论：私钥 + 解锁口令双双公开。任何人可在此前克隆期获取并以“Grassic Keyboard”名义签名发布恶意更新。这把 key 永久烧毁。**

## 2. 处置：必须轮换，public 无法“撤销泄露”

- **轮换 keystore 是唯一有效补救。** public 仓库存在 fork 与 SHA 缓存，改写历史 + 强推**不能**收回已扩散的副本，只减少后续新访问者拿到的面。
- 换 key 后签名不同，**已安装旧版的设备无法原地升级**，只能卸载后重装新版。已分发的旧 APK 必须下架，并视为“可被冒充”，不再可信。

### 2.1 轮换步骤（在本机终端执行）

```bash
cd ~/GrassicKeyboard

# a. 隔离旧 key（先备份，不直接删）
mkdir -p ~/burned-keys
mv GrassicKeyboard.keystore ~/burned-keys/GrassicKeyboard.BURNED.$(date +%F).keystore

# b. 生成新 keystore，强随机口令只写入被 gitignore 的 keystore.env
NEWPASS="$(openssl rand -base64 24 | tr -d '/+=')"
keytool -genkeypair -v -keystore GrassicKeyboard.keystore \
  -alias grassic -keyalg RSA -keysize 2048 -validity 10000 \
  -storepass "$NEWPASS" -keypass "$NEWPASS"   # 执行时会提示填写 DN（可回车用默认）
printf 'export GRASSIC_KS_PASS="%s"\nexport GRASSIC_KEY_PASS="%s"\n' "$NEWPASS" "$NEWPASS" > keystore.env

# c. 用新 key 重新打包，并验证证书已变
source keystore.env && ./build.sh
$HOME/Android/Sdk/build-tools/36.0.0/apksigner verify --print-certs build/apk/app.apk
```

- 新口令请另存到密码管理器；**切勿复用旧口令或其任何变体**。
- alias 保持 `grassic`，`build.sh` 已改为从环境变量读取，无需再改脚本。

### 2.2 仓库清理（public 现实 + 破坏性，按需授权）

优先 **删库重建**（最干净）。若保留仓库，则请求 GitHub Support 清除缓存对象，并考虑用 `git-filter-repo` 重写历史后强推：

```bash
git clone --mirror . ../GK-mirror-$(date +%F).git            # 全量裸备份
pipx install git-filter-repo
git filter-repo --invert-paths --path GrassicKeyboard.keystore --path MANIFEST.MF
git remote add origin git@github.com:danhuangjar/GrassicKeyboard.git
git push --force --all origin && git push --force --tags origin
```

> 说明：上述 `filter-repo` / `force-push` / 删除旧 keystore 本体均为**不可逆**操作，须由维护者本人确认后执行；即便完成，也不等于“已修复”，仅缩小暴露面。

## 3. 长期发版约定（防复发）

1. **签名私钥永不入库**：`.gitignore` 已覆盖 `*.keystore` / `*.jks` / `keystore.env` / `MANIFEST.MF`。新增敏感文件先加 ignore 再落地。
2. **口令不落盘、不进脚本**：`build.sh` 一律用 `env:GRASSIC_KS_PASS` / `env:GRASSIC_KEY_PASS`；缺变量即 `exit 1`。真实值只放本机 `keystore.env`（不提交）与密码管理器。
3. **首次提交前自查**：新仓库初始 commit 前先确认 `.gitignore` 生效，避免把 keystore 连同口令一起进历史（本次事故根因）。
4. **产物命名对齐版本**：`build.sh` 从 `AndroidManifest.xml` 的 `versionName` 取版本号，避免安装包名与实际版本脱节。
5. **泄露即轮换**：一旦怀疑 key 泄露，按第 2 节轮换并公开告知用户重装，不做“只改脚本不改 key”的假修复。

## 4. 本次改动的验证边界

- 已静态验证：XML 良构；Java 引用的 45 个 `R.id` 与布局定义一一对应；符号层 30 个 `tag="commit"` 键与 `SYMBOLS[]` 数组（30 项，转义感知计数）对齐；`build.sh` 无明文口令残留、env 传参与缺口令校验分支就位；`keystore.env` 已被忽略。
- 沙箱内无 `aapt2`/`javac`，**未做真机/编译验证**：符号层切换、DEL 长按连删、上屏行为需在有 Android 工具链的环境 `./build.sh` 后上机回归。
