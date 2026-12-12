# Coyote Watch — Wear OS BLE test build

第一版是小米 Watch 2 独立运行的 BLE 扫描、连接、服务发现、通知订阅和电量读取测试端。

## 当前版本功能
- 扫描 BLE 广播设备
- 自动连接名称为 `47L121000` 的郊狼 3.0 主机
- 发现 V3 服务 `180C`
- 识别写入特征 `150A` 和通知特征 `150B`
- 读取电量特征 `180A / 1500`（设备实际提供时）
- 显示 GATT 通知数据

## 安全与功能边界
此测试版本**不发送刺激输出控制指令**，也不修改设备强度或软上限。先用真实手表验证扫描、连接、服务发现、电量和通知链路。后续如扩展控制，必须先核对 V3 协议和设备反馈，并加入明确的强度上限、用户确认、断连停止及故障保护。

## 在线编译
1. 将解压后的项目所有文件上传到 GitHub 仓库根目录（确保 `.github/workflows/build.yml` 也上传）。
2. 打开仓库 Actions。
3. 运行 `Build Wear OS APK`。
4. 成功后在 Artifacts 下载 `CoyoteWatch-WearOS-debug`。
5. 解压 artifact，安装 APK 到小米 Watch 2。

## 关键协议参考
DG-LAB 官方公开协议仓库：
https://github.com/dungeonlab-open/dglab-bluetooth-protocol
V3 文档说明：主机名 `47L121000`；服务 `180C`；写入 `150A`；通知 `150B`；电量特征 `1500`。
