# 爱家（AiJia Lite）

移动爱家（原和家亲）智能插座精简版安卓客户端，安装包约 58KB。

作者微信：duiin66

---

## 功能

- 账号登录：密码登录 / 短信验证码登录
- 设备列表：在线状态
- 开关控制：支持多路开关设备
- 童锁：锁定插座实体按键
- 定时任务：查看、添加、启用 / 停用、删除
- 倒计时：N 分钟后打开或关闭
- 设备信息：固件 / 软件版本 / 设备 ID，支持重命名
- 通用参数识别：`switch_*`、`power*`、`outlet*`、`relay*`、`onoff*`、`plug*` 以及值为 `0/1` 的参数自动生成控制项

## 使用说明

1. 安装 `aijia-lite.apk`（Android 7.0 及以上）
2. 打开后输入手机号和和家亲 / 移动爱家登录密码；没设置过密码可切换到「验证码登录」
3. 设备列表中点设备进入操作页
4. 开关 / 童锁：点右侧按钮切换，状态立即更新
5. 添加定时：选择执行动作（打开 / 关闭）、时间、重复日（不选则仅执行一次）
6. 倒计时：输入分钟数，选择结束后打开还是关闭
7. 设备信息：点顶部设备名，查看信息并修改名称
8. 退出登录：右上角「退出」

## 注意事项

- 仅支持走 AndLink 云参数接口的设备（如 MC010-W 等移动爱家 / AndLink 接入的插座、开关、排插等开关量设备）。通过第三方 SDK 接入的设备（海尔、美的、小米、博联等）不支持。
- 本软件不包含任何账号、密码或密钥，需使用自己的账号登录。
- 接口来自对官方 APP 的抓包与反编译分析，官方更新后可能失效。
- 定时任务依赖云端 `timeTask` 接口，cron 规则与官方一致。
- 请仅用于个人学习与自用，勿用于商业或非法用途。

## 免责声明

本软件为个人学习交流项目，与移动爱家官方无关；使用本软件产生的任何后果由使用者自行承担。

## 二创声明

- 允许自由修改、二创、分发，但需保留原作者署名（作者微信：duiin66）并注明原仓库链接。
- 二创版本请勿冒充官方版本，请勿加入恶意代码、收费激活、隐私窃取等功能。
- 基于本项目二创产生的作品，其作者自行承担相应责任。

## 技术说明

- 登录：`POST https://base.hjq.komect.com/base/user/passwdLogin`
  - `authdata = sha1("fetion.com.cn:" + 密码)`
  - `virtualAuthdata = md5(密码)`
- 平台凭证：`GET https://andlink.komect.com:443/espapi/cloud/json/loginByApp?cloudName=CMCC&keyType=0`
  - Header：`API_KEY: <JSESSIONID>:010108:<环境号>`
- 设备列表：`GET /espapi/v3/cloud/json/family/devices/list?...`
- 参数读取：`GET /espapi/v3/cloud/json/family/devices/parameters/get?deviceId=`
- 控制：`PUT /espapi/cloud/json/devices/{id}/parameters`
  - Body：`{"deviceId":"...","parameters":{"param":[{"name":"switch_1","content":"1"}]}}`
- 定时：`GET/POST /espapi/cloud/json/timeTask`，`PUT/DELETE /espapi/cloud/json/timeTask/{id}`
  - 重复：`0 mm HH ? * 1,2,3,4,5,6,7`（1=周日 … 7=周六）
  - 单次 / 倒计时：`ss mm HH dd MM ? yyyy`
- 重命名：`PUT /espapi/cloud/json/devices/{id}`
  - Body：`{"device":{"desc":"名称","newDevice":false}}`

## 构建

需要 JDK 8+、Android SDK build-tools（`d8`、`apksigner`、`aapt2`）与 `android.jar`：

```
javac --release 8 -cp android.jar -d classes src/com/lcs/hjqplug/MainActivity.java
java -cp d8.jar com.android.tools.r8.D8 --release --min-api 24 --lib android.jar --output dex classes/...class
aapt2 compile --dir res -o compiled.zip
aapt2 link -o base.apk -I android.jar --manifest AndroidManifest.xml compiled.zip
# 将 classes.dex 追加进 base.apk 后使用 apksigner 签名
```

`app/build_app.py` 为本项目实际使用的自动打包脚本，可按本机工具路径修改后使用。
