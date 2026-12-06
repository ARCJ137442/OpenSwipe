# OpenSwipe 项目工作规则

面向在本仓库工作的 AI/开发者。用户全局规则仍然优先；本文件只记录项目特有、下次改代码时必须知道的事。

## 当前状态

- 已发布 **1.3.1**（2026-12-06，`versionCode 6`）：未命中回放默认只回放点按。`main` 是交付线；`dev` 是集成线。
- 下一开发线 **1.4.0**：统一触发模型，设计契约在 [docs/plan/GESTURE-TRIGGER-MODEL.md](docs/plan/GESTURE-TRIGGER-MODEL.md)，状态在 [docs/ROADMAP.md](docs/ROADMAP.md)。
- 1.3.1 已可日常使用；不要为了重构把已修好的触摸接收/回放路径改回旧形态。

## 构建与验证

```bash
./gradlew :app:testDebugUnitTest :app:assembleDebug
./gradlew :app:assembleRelease   # 发布前；输出未签名 release APK
```

- JDK 21、Android SDK 35；`local.properties` 由本机提供，不提交。
- 当前测试基线：54 项 JVM 测试；新增/修改判定逻辑必须补纯 JVM 测试。
- 发布前跑 lintVital（`assembleRelease` 会触发），并记录 APK 的 SHA-256 与版本号。

## 架构入口

- 运行链路与不变量：[docs/ARCHITECTURE.md](docs/ARCHITECTURE.md)
- 配置/动作/窗口：`app/src/main/java/com/openswipe/{model,gesture,overlay,action,service}/`
- 当前边界：[KNOWN-LIMITATIONS.md](KNOWN-LIMITATIONS.md)
- 已交付历史：[CHANGELOG.md](CHANGELOG.md)；未来计划只看 ROADMAP，不写进本文件。

## 不可违反的项目约束

1. **触摸接收**：不检查 `FLAG_IS_ACCESSIBILITY_EVENT (0x800)`；传感器保持类型 2032、flags 808、系统栏默认内缩，不对传感器调用 `setFitInsetsTypes(0)`；分区用屏幕原始坐标绑定。
2. **回放**：传感器让路等两帧；点击 10 ms；一次会话只结算一次；取消/切窗/息屏不重试已接受的注入。
3. **隐私**：无广告/追踪/后台轮询；只有用户配置的 HTTP 动作联网；不记录输入内容、界面文字、机型/厂商；HTTP 头/正文/响应不落日志。
4. **配置**：读取失败安全失败、使用默认值但不覆盖原数据；v3 是当前格式，1.4.0 才升 v4；迁移必须保持旧 SWIPE/TOUCH 的精确边界。
5. **权限**：不新增权限，除非有单独产品决定和文档。
6. **能力上限**：新增功能不要引入固定枚举上限；默认值服务日常，高级数量用「自定义」渐进披露；客观限制必须写明依据。
7. **AI 使用披露**：每次提交/推送前更新 [docs/AI-USAGE.md](docs/AI-USAGE.md)，只使用维护者提供的模型信息或 Harness 直接返回的可公开字段；遇到内部路由标识，写“底层模型未披露/未知”，不记录标识本身，不读本地网关配置反推、不猜。
8. **独立产品表述**：README、文档、代码注释、Release 说明不引用竞品、逆向分析或第三方实现细节；只描述 OpenSwipe 自己的行为、兼容边界与 Android 平台事实。

## 设计默认值

- 用户偏好差异优先做成**可配置项 + 推荐默认值**，不要强迫二选一。
- 「主动作/次动作」只是两个默认距离片的旧名称；新模型按「距离片 → 动作簇」泛化。
- 默认值：HOLD 松手按总时长结算、动作失败继续、失败 Toast 可开关、详细日志默认关闭、未命中回放默认只回放点按。
- 不要为假想需求预建平台；但已观察到的真实偏好差异必须保留选择。

## 分支与交付

- 功能/修复从 `dev` 开工作分支，完成后合入 `dev`；`main` 只接收已验证的成熟版本。
- 推送 `dev` 可用于留档/评审；合并 `main`、打 tag、发布需要该步骤的明确决定。
- 提交遵循 Conventional Commits 与 SemVer；规则见 [CONTRIBUTING.md](CONTRIBUTING.md)。
- 文档变更与代码变更分开提交；不要让 CLAUDE.md 变成变更日志。

## 文档地图

- [docs/README.md](docs/README.md)：读者入口与文档职责
- [docs/ROADMAP.md](docs/ROADMAP.md)：唯一需求/状态清单
- [docs/ARCHITECTURE.md](docs/ARCHITECTURE.md)：当前实现与不变量
- [docs/plan/GESTURE-TRIGGER-MODEL.md](docs/plan/GESTURE-TRIGGER-MODEL.md)：1.4.0 设计契约
- [docs/AI-USAGE.md](docs/AI-USAGE.md)：AI 参与模型、角色与披露规范
- [docs/archive/README.md](docs/archive/README.md)：历史文档，只用于追溯
