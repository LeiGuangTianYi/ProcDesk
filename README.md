# 进程管理（ProcDesk）

**一个带 Root 权限的 Android 进程清理工具：列出第三方应用与系统应用的进程，可单个停止、批量多选清理或一键极致清理，并提供控制中心磁贴快捷入口。**

独立 Root APK，**不是 LSPosed 模块**，无需勾选作用域、无需重启；不申请网络权限，仅读取已安装应用信息。界面参照 ColorOS 进程管理的深色风格实现。

| 项 | 说明 |
| --- | --- |
| 包名 | `cn.local.procdesk` |
| 版本 | 1.2.1（versionCode 4） |
| 最低 / 目标 SDK | Android 12（minSdk 31）/ targetSdk 34 |
| Root 方式 | `su -c` 执行快照与停止命令，实测 SukiSU Ultra |
| 实测机型 | 小米 17 Ultra，澎湃 OS 3，Android 16（界面参考一加 13 ColorOS 进程管理） |
| 网络权限 | 无，纯本地运行 |

![进程管理主界面](docs/screenshots/procdesk-main.png)

**下载**：[ProcDesk-1.2.1.apk](https://github.com/LeiGuangTianYi/ProcDesk/releases/download/v1.2.1/ProcDesk-1.2.1.apk) ｜ [源码包](https://github.com/LeiGuangTianYi/ProcDesk/releases/download/v1.2.1/ProcDesk-1.2.1-source.zip) ｜ [全部 Release](https://github.com/LeiGuangTianYi/ProcDesk/releases)

## 功能一览

- **进程快照**：同一应用的多个进程归并为一行，RSS 加总，按常驻内存排序，显示占设备总内存的百分比与 RSS 大小。
- **两栏切换**：「第三方应用」「系统应用」分类浏览，切换时仅用文字高亮区分选中状态，不加下划线。
- **单个停止**：
  - 第三方应用点右侧停止键，直接强行停止整个应用；
  - 系统应用先弹出详情确认；
  - 点应用名称可进入进程列表，按 PID 结束指定的单个进程。
- **保护名单**：长按应用可保护 / 取消保护，分身独立记录。系统界面、电话、桌面、输入法、常驻服务等关键组件自动锁定，不参与清理。
- **极致清理**：一键结束两栏中所有未保护的应用，不弹勾选框、不做二次确认。需保留的应用请提前长按保护。
- **多选清理**：右上角双勾图标进入多选，跨分类保留已选项目；全选 / 取消全选只作用于当前分类；底部栏批量清理已选应用。
- **清理后复查**：停止后先做一次复查，约 2.3 秒再延时复查一次，统计「已结束 / 新进程 / 仍在运行 / 未确认」，点状态栏结果可查看逐应用明细。
- **控制中心磁贴**：内置快捷设置磁贴（TileService），下拉控制中心可直接进入本工具；未在 Root 管理器授权时，引导页可跳转 Root 管理器。

## 使用

1. 安装 `ProcDesk-1.2.1.apk`，在 SukiSU Ultra（或同类 Root 管理器）的超级用户页搜索 `cn.local.procdesk`，核对应用名「进程管理」后授予 Root 权限，并允许读取已安装应用信息。
2. 下拉控制中心，点击三竖条磁贴进入。若磁贴未显示，可在控制中心编辑页手动添加，或在应用右上角说明菜单中请求添加磁贴。
3. 浏览进程列表：
   - 第三方应用点右侧停止键即强行停止；系统应用在详情中确认后停止；
   - 点应用名称，可按 PID 单独结束某个进程；
   - 长按应用可保护或取消保护。
4. **极致清理**：点顶部「极致清理」立即结束两栏所有未保护应用，不再询问。清理可能暂停通知、同步及未保存数据；被系统拉起的进程会在复查结果中显示为「新进程」。
5. **多选清理**：右上角双勾进入多选，勾选后在底部点「清理」；点取消或返回放弃选择。
6. 卸载前先在 Root 管理器撤销本应用权限，再卸载应用。

## 工作原理

- 快照：`su -c "ps -A -o UID,PID,RSS,NAME"` 读取进程，结合包管理器按包名与 UID 归并。
- 整应用停止：`cmd activity force-stop --user <用户> <包名>`。
- 单进程结束：校验 `/proc/<pid>/status` 的 UID 与 `/proc/<pid>/comm` 后 `kill -9 <pid>`。
- 保护名单与关键组件判断在本地 SharedPreferences 与内置清单中完成。

## 范围与限制

- 按包名及 UID 匹配主用户（user 0）与 999 分身中可识别的进程；仅支持主用户也已安装的分身应用。
- 自定义进程名、隔离进程、其他用户及系统原生守护进程不在处理范围内。
- RSS 包含共享页面内存，进程数值不能直接相加当作可释放内存。
- 不接管系统「最近任务」里的清理按钮；系统可能自动重新拉起被结束的进程。
- 停止应用会暂停其通知、后台任务与未保存数据，重新打开应用后恢复。

## 构建

环境：Windows PowerShell、JDK 17、Android SDK platform 34、build-tools 34.0.0。解压源码后在项目目录运行：

```powershell
powershell -NoProfile -ExecutionPolicy Bypass -File .\build.ps1 -sdk D:\apkbuild\android-sdk
```

脚本在项目内生成本地签名文件 `local.jks` 与 `signing.txt`，这两个文件不入库，需自行保管。自行构建的不同签名 APK 不能直接覆盖已安装版本。

## 版本

| 版本 | 说明 |
| --- | --- |
| 1.2.1 | 两栏切换去掉下划线，仅文字高亮；普通 / 多选模式同步生效。 |

## 参考

界面与交互参考开源项目 LuckyTool 的 `ForceDisplayProcessManagement`、`ProcessManagerTile`、`IntentUtils`，本仓库为独立实现，未打包对方源码。
