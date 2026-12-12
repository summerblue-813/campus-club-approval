# 校园社团活动审批系统

- 后端：Spring Boot 3 + MyBatis 注解 Mapper
- 前端：Vue 3 + Vite + Element Plus
- 数据库：MySQL 8
- 当前进度：4 种角色、2 个社团、6 种状态、两级审批（社团初审 → 团委终审），支持退回修改与撤回；管理员看板、公示与异议、用户管理、社团管理、申请历史留痕、分页筛选、ECharts 数据图表、Excel / CSV 导出、申请表单补全与附件上传、站内消息通知、超时催办与升级定时任务均已上线

## 目录结构

```text
campus-club-approval/
├── db/
│   ├── schema.sql                  # 建库、建表、测试数据（会重建表）
│   ├── upgrade-01-roles.sql        # 增量升级：2 角色 → 4 角色（第一步）
│   ├── upgrade-02-clubs.sql        # 增量升级：社团表 + 6 状态（第二步，只能执行一次）
│   ├── upgrade-04-objection.sql    # 增量升级：公示异议表（可重复执行）
│   ├── upgrade-05-user-enabled.sql # 增量升级：账号启停字段（只能执行一次）
│   ├── upgrade-06-history.sql      # 增量升级：申请历史留痕表（可重复执行）
│   ├── upgrade-07-application-form.sql # 增量升级：预算 / 理由 / 附件字段（只能执行一次）
│   ├── upgrade-08-message.sql      # 增量升级：站内消息表（可重复执行）
│   └── upgrade-09-timeout.sql      # 增量升级：超时催办 / 升级标记（只能执行一次）
├── backend/
│   ├── pom.xml
│   ├── mvnw / mvnw.cmd             # Maven Wrapper，可不装 Maven
│   ├── .mvn/
│   └── src/main/
│       ├── java/com/example/club/
│       │   ├── CampusClubApplication.java
│       │   ├── common/             # 统一异常处理
│       │   ├── config/             # CORS
│       │   ├── controller/         # 登录、申请、社团初审、团委终审
│       │   ├── dto/                # 请求/响应对象
│       │   ├── entity/             # User、Application、Role、ApplicationStatus
│       │   ├── mapper/             # MyBatis 注解 Mapper
│       │   ├── service/            # 状态流转、角色校验、消息、超时扫描
│       │   └── task/               # @Scheduled 定时任务
│       └── resources/application.yml
├── frontend/
│   ├── package.json
│   ├── vite.config.js
│   └── src/
│       ├── views/Login.vue         # 登录页（6 个测试账号）
│       ├── views/StudentHome.vue   # 学生工作台：提交 / 修改重提 / 撤回
│       ├── views/ClubLeaderHome.vue# 社团负责人工作台：本社团初审
│       ├── views/TeacherHome.vue   # 团委老师工作台：终审
│       ├── views/AdminHome.vue     # 管理员工作台：申请概览（分页筛选）+ 异议处理 + 用户管理 + 社团管理
│       ├── views/Publicity.vue     # 公示页（无需登录，可提异议）
│       ├── components/AppHeader.vue # 顶部栏 + 消息铃铛
│       ├── components/HistoryDialog.vue # 审批记录时间线弹窗
│       ├── components/EChart.vue   # ECharts 容器组件（自适应尺寸）
│       ├── components/AttachmentUpload.vue # 附件上传（pdf/图片，≤10MB）
│       ├── api.js / auth.js / status.js
│       └── styles.css
└── README.md
```

## 角色

四种角色（`user.role` 存的就是下面的大写枚举名）：

| 角色 | 权限 | 状态 |
| --- | --- | --- |
| `STUDENT` 学生 | 提交申请、修改被退回的申请、撤回审批中的申请、查看进度 | 可用 |
| `CLUB_LEADER` 社团负责人 | 查看本社团待初审申请，通过或退回 | 可用（只能操作本社团） |
| `TEACHER` 团委老师 | 查看社团初审通过的申请，通过或驳回 | 可用 |
| `ADMIN` 管理员 | 查看全部申请与统计、处理公示异议、用户管理（社团管理待下一步） | 看板 + 异议 + 用户管理可用 |

社团归属：`user.club_id` 指向 `club.id`；学生提交的申请会自动带上所属社团，社团负责人只能看到 `club_id` 与自己一致的申请。团委老师和管理员不绑定社团。

## 六种状态

| 值 | 状态 | 说明 |
| --- | --- | --- |
| 0 | 待社团初审 | 学生提交或修改重提后的初始状态 |
| 1 | 待团委审批 | 社团负责人通过后进入 |
| 2 | 已通过 | 团委老师通过，流程结束 |
| 3 | 社团退回 | 社团负责人退回，学生可修改后重新提交 |
| 4 | 团委驳回 | 团委老师驳回，学生可修改后重新提交 |
| 5 | 已撤回 | 学生在 0 / 1 状态主动撤回，可修改后重新提交 |

```text
0 待社团初审 --社团通过--> 1 待团委审批 --团委通过--> 2 已通过
  │                          │
  └--社团退回--> 3           └--团委驳回--> 4

3 / 4 / 5 --学生修改并重新提交--> 0
0 / 1     --学生撤回--> 5
```

两个约定：

- 学生改内容后一律**重新走社团初审**（内容变了，社团要重新看一眼），并清空上一轮的退回 / 驳回意见。
- 每次流转都带前置状态条件更新（`WHERE id = ? AND status = ?`），两个人同时点审批时只有一个能成功，另一个提示“已被他人处理”。

## 公示与异议

公示不是一个独立状态，而是**状态 2「已通过」的一个视图**：申请从 `1 待团委审批` 变成 `2 已通过` 的瞬间，就自动出现在公示列表里，不需要额外写表。

| 环节 | 规则 |
| --- | --- |
| 公示列表 | 所有状态为 2 的申请；`/publicity` 页面**无需登录**即可查看，登录后入口在右上角「公示板」和登录页底部 |
| 提出异议 | 任意登录角色都可以对公示中的申请提异议，理由必填（≤200 字）；未登录访问只能浏览，点按钮会提示先登录 |
| 异议成立 | 管理员操作后，申请从 `2 已通过` 打回 `4 团委驳回`，驳回意见自动写成「【公示异议成立】+ 异议理由」，学生可修改后重新走审批 |
| 异议不成立 | 申请保持 `2 已通过`，继续公示，异议记录保留处理人 / 处理时间 |

> **状态码对应关系**：需求里说的「复审通过（4）」在本系统里是 **`2 已通过`**（本系统的 4 是「团委驳回」）。所以公示触发条件取 2，异议成立打回 4，正好接回现有的 6 状态机，没有新增第 7 个状态。如果希望异议成立后进入一个独立的「已作废」状态，可以再加。

异议记录存在 `objection` 表：`status` 0 待处理 / 1 成立 / 2 不成立，同时保存提交人、提交时间、处理人、处理时间和处理说明。

## 申请历史与分页筛选

### 历史留痕

每次状态变化都会往 `application_history` 写一条记录，页面上的「记录」按钮打开时间线弹窗（[HistoryDialog.vue](campus-club-approval/frontend/src/components/HistoryDialog.vue)）。

| action | 含义 | 谁触发 | 状态变化 |
| --- | --- | --- | --- |
| `SUBMIT` | 提交申请 | 学生 | — → 0 |
| `RESUBMIT` | 修改后重新提交 | 学生 | 3 / 4 / 5 → 0 |
| `WITHDRAW` | 撤回申请 | 学生 | 0 / 1 → 5 |
| `CLUB_APPROVE` | 社团初审通过 | 社团负责人 | 0 → 1 |
| `CLUB_REJECT` | 社团退回 | 社团负责人 | 0 → 3 |
| `TEACHER_APPROVE` | 团委审批通过 | 团委老师 | 1 → 2 |
| `TEACHER_REJECT` | 团委驳回 | 团委老师 | 1 → 4 |
| `OBJECTION_ACCEPT` | 公示异议成立，申请被打回 | 管理员 | 2 → 4 |

记录里保存了操作人姓名 / 角色的快照，所以后面改了姓名或停用账号，历史记录也不会变。

查看权限：学生只能看自己的申请；社团负责人只能看本社团的申请；团委老师和管理员可以看全部。其他人访问返回 403。

> 历史功能是后加的，`schema.sql` 里的示例申请没有历史记录，打开会显示「暂无审批记录」；新提交或新审批的申请会正常记录。

### 分页与筛选

学生「我的申请」和管理员「全部申请」都改成了服务端分页：

- 参数：`page`（从 1 开始）、`size`（1-100，页面提供 10 / 20 / 50）、`status`（不传或 -1 表示全部）、`keyword`。
- 学生关键词匹配：活动名称、场地。
- 管理员关键词匹配：活动名称、场地、申请人姓名。
- 学生分页接口返回 `{ list, total, page, size }`；管理员统计接口 `/api/admin/stats` 固定统计全系统，不受筛选影响。

## 数据图表

管理员「申请概览」顶部有三张 ECharts 图表，数据来自 `/api/admin/stats/charts`，都是全系统聚合结果：

| 图表 | 内容 | 数据来源 |
| --- | --- | --- |
| 申请状态分布（环形饼图） | 6 种状态各自数量，中心显示总申请数 | `application.status` 分组统计 |
| 社团申请数（横向柱状图） | 每个社团的申请总数，按数量排序 | `application` 关联 `club` 分组统计 |
| 近 7 天提交趋势（折线图） | 最近 7 天每天新增申请数，没有数据的日期补 0 | `application.created_at` 按天分组 |

> 图表依赖 `echarts`（已写入 `frontend/package.json`）。拉代码或切换分支后需要先在 `frontend` 目录执行一次 `npm install`；如果 `node_modules` 是旧的，也要重装才会装到 echarts。

前端用一个通用组件 [EChart.vue](campus-club-approval/frontend/src/components/EChart.vue) 封装初始化、`setOption` 更新和尺寸自适应（`ResizeObserver`），切换页签或缩放窗口时会自动 `resize`。

## 数据导出

管理员「全部申请」右上角有【导出 Excel】和【导出 CSV】两个按钮：

- 导出**沿用当前筛选条件**（状态 + 关键词），但**不受分页限制**，会把所有匹配行都导出来。
- 列固定为：申请ID、活动名称、活动场地、申请人、社团、状态、退回/驳回意见、提交时间、更新时间。
- `.xlsx` 由后端用 JDK 自带的 zip + 手写 OOXML 生成（`common/ExcelExporter.java`），**没有引入 Apache POI 等新依赖**；单元格统一是文本，表头冻结、样式、公式不支持。
- `.csv` 带 UTF-8 BOM，Excel 直接双击打开中文不会乱码；逗号、引号、换行会自动转义。
- 文件名形如 `applications-20261211-090758.xlsx`；接口只允许 ADMIN，学生/未登录分别返回 403 / 401，`format` 只接受 `xlsx` / `csv`，其它值返回 400。

## 申请表单与附件

学生提交页（`/student`）现在包含五个输入项：

| 字段 | 说明 |
| --- | --- |
| 活动名称 / 活动场地 | 原有字段 |
| 活动预算 `budget` | 必填，单位元，0 ~ 9999999.99，保留两位小数 |
| 申请理由 `reason` | 必填，≤500 字 |
| 附件 `attachment_path` | 可选，PDF / JPG / JPEG / PNG / WEBP，单个 ≤10MB |

附件流程是「先上传、再提交」：

1. 前端选择文件后调用 `POST /api/applications/attachment`（multipart，字段名 `file`），后端保存并返回相对路径，例如 `20261211/3f2a...c1.pdf`；
2. 提交 / 修改申请时把这个路径放进 `attachmentPath`，后端会校验路径格式和文件是否存在，然后写入 `application.attachment_path`；
3. 「我的申请」表格里点【下载】调用 `GET /api/applications/{id}/attachment`，受权限控制（本人 / 本社团负责人 / 团委老师 / 管理员）。

存储位置：默认 `backend/uploads/`（相对于后端工作目录），按 `yyyyMMdd` 分目录、文件名是 UUID，**不入 git**（已加入 `.gitignore`）。可通过环境变量 `UPLOAD_DIR` 换目录：

```powershell
$env:UPLOAD_DIR = "D:\campus-uploads"
```

上传限制写在 `application.yml`：`spring.servlet.multipart.max-file-size: 10MB`、`max-request-size: 12MB`；超过限制返回 400「附件不能超过 10MB」。

> 注意：附件只是保存和下载，没有做图片压缩、预览、病毒扫描或清理孤儿文件，生产环境需要补充。

## 消息通知

站内消息存在 `message` 表（`user_id` 接收人、`content` 内容、`is_read` 0/1、`create_time`），由申请流程的关键节点自动生成：

| 触发事件 | 接收人 | 消息内容示例 |
| --- | --- | --- |
| 学生提交申请 | 该社团所有**启用的**社团负责人 | 「李四提交了活动申请「校园摄影展」，请及时初审。」 |
| 社团初审通过 | 所有**启用的**团委老师 | 「赵社长已初审通过「校园摄影展」，请复审。」 |
| 社团退回 | 学生本人 | 「你的活动申请「校园摄影展」被社团退回，原因：……。」 |
| 团委通过 / 驳回 | 学生本人 | 「你的活动申请「校园摄影展」已通过团委审批。」/「……被驳回，原因：……。」 |

前端在顶部栏右上角有一个铃铛按钮：

- 有未读消息时显示红色数字角标（超过 99 显示 `99+`）；
- 点击展开最近 50 条消息，未读项高亮并带红点；
- 点某条消息 → 调 `POST /api/messages/{id}/read`，角标减一；
- 点「全部已读」→ 调 `POST /api/messages/read-all`，角标清零。

**没有 WebSocket**：未读数只在页面加载、切换路由、打开消息面板时请求一次，所以别人操作后需要刷新页面或切一下路由才会更新。

> 消息只发给「启用状态」的负责人和团委老师；被停用的账号不会收到新消息。消息目前只保留最近 50 条，没有删除/分页。

## 超时提醒与升级（定时任务）

后端用 `@Scheduled` 定时扫描（[TimeoutTask.java](campus-club-approval/backend/src/main/java/com/example/club/task/TimeoutTask.java) → [TimeoutService.java](campus-club-approval/backend/src/main/java/com/example/club/service/TimeoutService.java)）：

| 逻辑 | 条件 | 动作 |
| --- | --- | --- |
| 48h 催办 | 状态为 0 待社团初审 / 1 待团委审批，且 `updated_at` 超过 `remind-minutes` | 给对应审核人发【催办】消息（0 → 该社团负责人，1 → 团委老师），并置 `reminded = 1` |
| 72h 升级 | 同样两个状态，且超过 `escalate-minutes` | 置 `escalated = 1`、`escalated_at = NOW()`，给所有管理员发【超时升级】消息；管理员申请列表显示红色「升级」标签 |

- 判断依据是 `updated_at`（进入当前状态的时间），不是 `created_at`。
- 防重复：`application.reminded` / `application.escalated` 标记；**状态流转、学生修改重提时会清零**，重新计时。
- 相关字段：`reminded`、`escalated`、`escalated_at`（见 [upgrade-09-timeout.sql](campus-club-approval/db/upgrade-09-timeout.sql)）。

### 阈值配置（单位：分钟）

默认 2880（48h）/ 4320（72h），可以用环境变量覆盖，无需改代码：

```yaml
app:
  timeout:
    enabled: "${TIMEOUT_ENABLED:true}"
    remind-minutes: "${TIMEOUT_REMIND_MINUTES:2880}"
    escalate-minutes: "${TIMEOUT_ESCALATE_MINUTES:4320}"
    scan-interval-ms: "${TIMEOUT_SCAN_INTERVAL_MS:60000}"
    initial-delay-ms: "${TIMEOUT_INITIAL_DELAY_MS:15000}"
```

### 临时演示（可选：2 分钟催办 / 3 分钟升级）

正式默认是 48h / 72h。若需要快速演示或截图，启动后端前用环境变量覆盖即可（不用改代码，也不影响默认配置）：

```powershell
$env:TIMEOUT_REMIND_MINUTES = "2"
$env:TIMEOUT_ESCALATE_MINUTES = "3"
$env:TIMEOUT_SCAN_INTERVAL_MS = "10000"
$env:TIMEOUT_INITIAL_DELAY_MS = "5000"
cd backend
mvnw.cmd spring-boot:run
```

流程：学生提交申请 → 等约 2 分钟 + 一次扫描 → 社团负责人铃铛收到【催办】；再等约 1 分钟 → 管理员铃铛收到【超时升级】，管理员申请列表出现「升级」标。

### 不想等？直接回填时间（立刻触发）

把 `updated_at` 改到阈值之前，等下一次扫描即可（默认扫描间隔 60 秒，演示配置 10 秒）：

```sql
-- 默认 48h/72h 阈值：改成 49 小时前，会同时命中催办和升级
UPDATE application SET updated_at = DATE_SUB(NOW(), INTERVAL 49 HOUR) WHERE id = 1;

-- 演示阈值 2/3 分钟时：
UPDATE application SET updated_at = DATE_SUB(NOW(), INTERVAL 3 MINUTE) WHERE id = 1;
```

> 这是单机定时任务，多实例部署会重复发送，生产环境需要分布式锁或调度中心；演示时保持单实例即可。

## 测试账号

密码全部是 `123456`。

| 账号 | 姓名 | 角色 | 所属社团 | 登录后进入 |
| --- | --- | --- | --- | --- |
| `zhangsan` | 张三 | 学生 | 摄影协会 | `/student` |
| `lisi` | 李四 | 学生 | 篮球社 | `/student` |
| `club_leader` | 王社长 | 社团负责人 | 摄影协会 | `/club-leader` |
| `club_leader2` | 赵社长 | 社团负责人 | 篮球社 | `/club-leader` |
| `teacher` | 李老师 | 团委老师 | — | `/teacher` |
| `admin` | 系统管理员 | 管理员 | — | `/admin` |

> `club_leader` 和 `club_leader2` 都进 `/club-leader`，但看到的申请范围不同，用来验证社团隔离。

用 `schema.sql` 初始化时，六种状态各准备了一条示例申请，登录后可以直接看到效果。

## 接口

所有业务接口都从请求头读取 `X-User-Id`（登录返回的 `id`），后端据此判断角色和数据范围。

| 方法 | 路径 | 说明 | 允许角色 / 条件 |
| --- | --- | --- | --- |
| POST | `/api/auth/login` | 登录，返回 id、姓名、角色、社团 | 全部 |
| GET | `/api/applications/mine` | 分页查看自己的申请：`page / size / status / keyword` | `STUDENT` |
| POST | `/api/applications` | 提交申请（含预算、理由、附件路径），状态置 0 | `STUDENT`，且已绑定社团 |
| PUT | `/api/applications/{id}` | 修改并重新提交，状态回到 0 | `STUDENT`，仅 3 / 4 / 5 状态 |
| POST | `/api/applications/attachment` | 上传附件（multipart，字段名 `file`），返回相对路径 | `STUDENT`，PDF / JPG / JPEG / PNG / WEBP，≤10MB |
| GET | `/api/applications/{id}/attachment` | 下载附件 | 学生本人 / 团委老师 / 管理员 / 本社团负责人 |
| POST | `/api/applications/{id}/withdraw` | 撤回申请，状态置 5 | `STUDENT`，仅 0 / 1 状态 |
| GET | `/api/applications/{id}/history` | 申请历史留痕 | 学生本人 / 团委老师 / 管理员 / 本社团负责人 |
| GET | `/api/applications/club/pending` | 本社团待初审列表 | `CLUB_LEADER`，需绑定社团 |
| POST | `/api/applications/{id}/club-review` | 社团初审：通过 → 1，退回 → 3 | `CLUB_LEADER`，只能审本社团 |
| GET | `/api/applications/pending` | 待团委审批列表（状态 1） | `TEACHER` |
| POST | `/api/applications/{id}/review` | 团委终审：通过 → 2，驳回 → 4 | `TEACHER` |
| GET | `/api/admin/applications` | 管理员申请列表：分页 + `status / keyword` 筛选 | `ADMIN` |
| GET | `/api/admin/stats` | 全系统统计：总数 / 待审批 / 已通过 / 退回驳回 / 已撤回 | `ADMIN` |
| GET | `/api/admin/stats/charts` | 图表数据：状态分布、社团分布、近 7 天趋势 | `ADMIN` |
| GET | `/api/admin/applications/export` | 导出申请（`format=xlsx/csv`，可带 `status` / `keyword`） | `ADMIN` |
| GET | `/api/publicity` | 公示列表（状态 2 的申请） | **无需登录** |
| POST | `/api/publicity/{applicationId}/objections` | 提出异议：`{"reason":"..."}` | 任意登录角色，仅状态 2 |
| GET | `/api/admin/objections` | 全部异议记录（待处理排前面） | `ADMIN` |
| POST | `/api/admin/objections/{id}/handle` | 处理异议：`{"accepted":true/false,"note":"..."}` | `ADMIN` |
| GET | `/api/admin/users` | 用户列表（含社团、启停状态） | `ADMIN` |
| POST | `/api/admin/users` | 新增用户：`{"username","password","realName","role","clubId"}` | `ADMIN` |
| PUT | `/api/admin/users/{id}` | 修改用户：`{"realName","role","clubId","enabled"}` | `ADMIN` |
| POST | `/api/admin/users/{id}/password` | 重置密码：`{"password":"..."}` | `ADMIN` |
| GET | `/api/admin/clubs` | 社团列表（带负责人、成员数、申请数） | `ADMIN` |
| POST | `/api/admin/clubs` | 新增社团：`{"name","description","leaderId"}` | `ADMIN` |
| PUT | `/api/admin/clubs/{id}` | 修改社团名称 / 简介 / 负责人 | `ADMIN` |
| GET | `/api/messages` | 最近 50 条站内消息 | 任意登录用户（只看自己的） |
| GET | `/api/messages/unread-count` | 未读数量 | 任意登录用户 |
| POST | `/api/messages/{id}/read` | 单条标记已读 | 消息接收人本人 |
| POST | `/api/messages/read-all` | 全部标记已读 | 任意登录用户 |

提交 / 修改申请：

```json
{
  "activityName": "校园摄影展",
  "location": "图书馆前广场",
  "budget": 1500.00,
  "reason": "展示社团成员作品，丰富校园文化生活。",
  "attachmentPath": "20261211/3f2a...c1.pdf"
}
```

`budget`（必填，0 ~ 9999999.99）、`reason`（必填，≤500 字）、`attachmentPath`（可选）都有后端校验；附件路径必须是上传接口返回的相对路径。

社团初审（通过时 reason 可为空，退回必填）：

```json
{
  "approved": false,
  "reason": "场地与消防通道冲突，请更换场地。"
}
```

团委终审同样用 `approved` + `reason`。

## 启动步骤

### 环境要求

- JDK 17 或更高
- MySQL 8.0+
- Node.js 18+ 和 npm
- Maven 3.9+（可选用项目自带的 Maven Wrapper）

### 第一步：导入数据库

全新环境直接用建库脚本（会 DROP TABLE，六种状态含示例数据）：

```bat
cd campus-club-approval
mysql -u root -p < db\schema.sql
```

PowerShell 不支持 `<` 重定向，用：

```powershell
Get-Content .\db\schema.sql -Raw | mysql -u root -p
```

也可以直接用 Navicat / DataGrip / MySQL Workbench 打开整体执行。

**已经有数据、不想清库**时用增量脚本，按顺序执行：

```bat
mysql -u root -p < db\upgrade-01-roles.sql
mysql -u root -p < db\upgrade-02-clubs.sql
mysql -u root -p < db\upgrade-04-objection.sql
mysql -u root -p < db\upgrade-05-user-enabled.sql
mysql -u root -p < db\upgrade-06-history.sql
mysql -u root -p < db\upgrade-07-application-form.sql
mysql -u root -p < db\upgrade-08-message.sql
mysql -u root -p < db\upgrade-09-timeout.sql
```

- `upgrade-01-roles.sql` 可重复执行，只补角色账号和注释。
- `upgrade-02-clubs.sql` **只能执行一次**：它会把旧状态码 0/1/2 映射成新的 0/2/4，并新增 `club` 表和 `club_id` 字段。重复执行会在 `ALTER TABLE user ADD COLUMN club_id` 处报 `Duplicate column name` 并中止，不会再改数据，属正常现象。
- `upgrade-04-objection.sql` 可重复执行，只建 `objection` 表，不动已有数据（公示/异议功能只需执行这一个）。
- `upgrade-05-user-enabled.sql` **只能执行一次**：给 `user` 加 `enabled` 字段（默认 1 启用）。重复执行会报 `Duplicate column name 'enabled'` 并中止。
- `upgrade-06-history.sql` 可重复执行，只建 `application_history` 表（申请历史留痕）。
- `upgrade-07-application-form.sql` **只能执行一次**：给 `application` 加 `budget / reason / attachment_path` 三列，老数据这三列为 NULL。
- `upgrade-08-message.sql` 可重复执行，只建 `message` 表（站内消息）。
- `upgrade-09-timeout.sql` **只能执行一次**：给 `application` 加 `reminded / escalated / escalated_at` 三列。

### 第二步：确认数据库密码

默认配置在 `backend/src/main/resources/application.yml`：

```yaml
username: root
password: 123456
```

如果你的 MySQL 密码不是 `123456`，改这里，或者在启动后端前设置环境变量：

```powershell
$env:DB_PASSWORD = "你的密码"
```

### 第三步：启动后端

```bat
cd backend
mvnw.cmd spring-boot:run
```

看到 `Started CampusClubApplication` 就表示启动成功，后端地址是 `http://localhost:8080`。

### 第四步：启动前端

```bat
cd frontend
npm install
npm run dev
```

> 管理员图表用了 ECharts，已写进 `package.json` 的 dependencies。如果 `node_modules` 是之前装好的旧版本，需要重新执行一次 `npm install` 把 echarts 装上，否则页面会报找不到模块 `echarts`。

浏览器打开 `http://localhost:5173`（端口被占用可加 `-- --port 3000`）。Vite 已经把 `/api` 代理到 `http://127.0.0.1:8080`。

后端 CORS 已允许 `localhost` / `127.0.0.1` 的任意本地端口，换端口不影响登录。

## 跑一遍完整流程

1. `zhangsan / 123456` 登录，提交一条申请 → 状态「待社团初审」。
2. 退出，`club_leader / 123456` 登录 → 只看到摄影协会的这条申请，点【通过】→ 状态「待团委审批」。
3. `teacher / 123456` 登录 → 待团委审批列表出现这条申请，点【驳回】并填写意见 → 状态「团委驳回」。
4. 回到 `zhangsan`，列表里能看到驳回意见，点【修改并重提】改完场地保存 → 状态回到「待社团初审」，旧意见清空。
5. 再用 `club_leader` 通过、`teacher` 通过 → 状态「已通过」。
6. 换个学生：`lisi / 123456` 提交一条申请，用 `club_leader` 登录应该**看不到**（属于篮球社），用 `club_leader2` 才能看到。
7. 撤回：`lisi` 在「待社团初审」状态下点【撤回】→「已撤回」，再点【修改并重提】→ 回到「待社团初审」。
8. 越权验证：学生直接调 `GET /api/applications/club/pending` 应返回 403；`club_leader2` 调摄影协会申请的 `club-review` 应返回 403。
9. `admin / 123456` 登录 → 管理员看板能看到全部申请，以及「全部 / 待审批 / 已通过 / 退回或驳回 / 已撤回」的数字和通过率；用学生账号调 `GET /api/admin/applications` 应返回 403。
10. 公示：不登录直接打开 `http://localhost:3000/publicity`（或登录后点右上角「公示板」），刚通过的申请会出现在列表里。
11. 异议：登录任意账号，在公示列表点【提出异议】，填写理由提交 → 发布列表不变；用 `admin` 登录进入「异议处理」标签页，能看到这条异议。
12. 异议成立：点【异议成立】→ 申请变成「团委驳回」，驳回意见显示「【公示异议成立】+ 理由」，同时从公示列表消失；学生登录后可以【修改并重提】。
13. 异议不成立：对另一条申请再提一条异议，点【异议不成立】→ 申请保持「已通过」，公示列表里仍然存在。
14. 用户管理：`admin` 登录 →「用户管理」页签 → 新增一个学生账号（选好社团）→ 用新账号登录能看到学生页；编辑该账号改姓名/社团；点【重置密码】换成 654321，旧密码登录失败、新密码成功。
15. 停用账号：在用户管理里点【停用】→ 该账号登录返回 403「账号已停用」，用它的 `X-User-Id` 调业务接口也返回 403；点【启用】后恢复。管理员自己那一行没有【停用】，改自己角色也会被后端拒绝。
16. 分页筛选：学生页「我的申请」和管理员「全部申请」都能按状态筛选、按关键词搜索，并切换每页 10 / 20 / 50 条；管理员上方的统计数字始终是全系统的，不受筛选影响。
17. 历史留痕：学生页某条申请点【记录】，能看到「提交 → 社团通过 → 团委通过」的时间线，含操作人、时间和意见；管理员「全部申请」也能打开同一份记录。
18. 社团管理：管理员「社团管理」页签 → 新增一个社团并指定负责人；负责人会同时绑定到该社团，社团列表显示成员数和申请数；点【编辑】可以改名称、简介、负责人。
19. 数据图表：管理员「申请概览」顶部能看到状态分布环形图、社团申请数柱状图、近 7 天提交趋势折线图；改一条申请状态后再点【刷新】/重新进入页面，数字会跟着变。
20. 数据导出：管理员「全部申请」先按状态/关键词筛选，再点【导出 Excel】或【导出 CSV】；下载的文件只包含筛选后的行，条数和表格上方的总条数一致。
21. 表单与附件：学生页填写活动名称、场地、预算、理由，选择 PDF 或图片附件后提交；「我的申请」里能看到预算、理由，点【下载】能取回附件；不填预算或理由会被前端和后端同时拦下。
22. 消息通知：学生提交后，对应社团负责人右上角铃铛出现红色「1」；社长初审通过后，团委老师的铃铛变成「1」；老师通过/驳回后，学生铃铛有未读；点开消息面板、点某条消息或【全部已读】后角标减少/消失。
23. 超时提醒：按「答辩演示」把阈值改成 2/3 分钟启动后端，提交一条申请后等待扫描 → 社团负责人收到【催办】；继续等 → 管理员收到【超时升级】，管理员申请列表出现红色「升级」标。学生重新提交或状态流转后，标记会清零重新计时。

## 迭代路线

| 步骤 | 内容 | 状态 |
| --- | --- | --- |
| 第一步 | 4 种角色：枚举、账号、登录、路由、各自工作台 | 已完成 |
| 第二步 | 社团数据模型、6 状态机、社团负责人初审、退回修改、撤回 | 已完成 |
| 第三步 A | 管理员看板：全部申请列表 + 统计概览（只读，无图表插件） | 已完成 |
| 第三步 B | 公示与异议：公开公示页、提异议、管理员处理（成立 / 不成立） | 已完成 |
| 第四步 | 管理员用户管理：新增账号、改角色/社团、重置密码、停用账号 | 已完成 |
| 第五步 | 管理员社团管理 + 申请历史留痕、分页与筛选 | 已完成 |
| 第六步 | 管理员数据图表（ECharts）：状态分布、社团分布、近 7 天趋势 | 已完成 |
| 第七步 | 管理员数据导出（Excel / CSV，沿用筛选条件） | 已完成 |
| 第八步 | 申请表单补全（预算 / 理由）与附件上传（PDF / 图片，本地存储） | 已完成 |
| 第九步 | 站内消息通知：提交→社长、初审通过→老师、审批结果→学生，顶部铃铛 + 未读角标 | 已完成 |
| 第十步 | 超时提醒与升级：@Scheduled 扫描，48h 催办、72h 升级管理员，阈值可配分钟 | 本次完成 |
| 后续可选 | 消息分页 / 删除、WebSocket 实时推送、多实例分布式锁、异议图片上传、操作审计日志导出、活动归档、附件预览 | 待定 |

## 常见问题

**后端报 `Access denied for user 'root'@'localhost'`**

数据库密码不对，修改 `application.yml` 或设置 `DB_PASSWORD`。

**报 `Unknown database 'campus_club'` / `Table doesn't exist`**

`db/schema.sql` 没有执行成功，重新导入。

**升级脚本报 `Duplicate column name 'club_id'`**

`upgrade-02-clubs.sql` 已经执行过了，不需要再跑；数据库没有被二次修改。

**升级脚本报 `Duplicate column name 'enabled'`**

`upgrade-05-user-enabled.sql` 已经执行过了，不需要再跑。

**账号登录报「账号已停用」**

管理员在用户管理里停用了该账号，点【启用】即可恢复；停用期间该账号调用接口同样返回 403。

**新增用户报「账号只能包含字母、数字、下划线，长度 3-50」/「密码长度需在 6 到 100 个字符之间」**

账号和密码的格式校验，按提示调整即可；账号重复会提示「账号已存在」。

**社团负责人看不到任何申请**

先确认该账号绑定了社团（`SELECT id, username, role, club_id FROM user;`），再确认申请状态是 0「待社团初审」；团委老师只看状态 1。

**公示列表是空的**

公示列表只展示状态 2「已通过」的申请。新提交的申请还在 0 / 1，需要走完社团初审 + 团委审批才会出现；被异议打回（4）或被撤回的申请会从公示里消失。

**提异议报「只有公示中的申请可以提出异议」**

说明这条申请当前不是「已通过」状态（可能已被处理或已被另一条异议打回），刷新公示列表后重试。

**审批记录里显示「暂无审批记录」**

历史功能是后加的，`schema.sql` 里的示例申请没有历史数据；新提交或新审批一次的申请就会有记录。学生只能看自己的申请记录，社团负责人只能看本社团的，其他人看别人的记录会返回 403。

**申请列表分页后统计数字对不上**

管理员「审批概览」调用的是 `/api/admin/stats`，统计全系统，不受筛选和分页影响；表格显示的是当前筛选条件下的当前页，两者本来就不一致。

**导出的 Excel / CSV 怎么没包含全部数据**

导出只包含**当前筛选条件**下的全部行，不受分页限制。想导出全部就把筛选清空再点导出。

**CSV 用 Excel 打开中文乱码**

CSV 已经带 UTF-8 BOM，正常双击打开不会乱码；如果仍有问题，用 Excel 的「数据 → 自文本/CSV」导入并选 UTF-8 编码。需要格式更完整就用【导出 Excel】。

**导出的 Excel 打开提示格式问题**

`.xlsx` 是后端用标准库生成的精简格式（没有样式、公式、冻结窗格），WPS / Excel / LibreOffice 都能打开；如果提示修复，优先用【导出 CSV】或把文件发给管理员排查。

**提交申请报「请填写活动预算」/「请填写申请理由」**

预算和理由都是必填项：预算范围 0 ~ 9999999.99，理由不超过 500 字。前端会先提示，绕过前端直接调接口后端也会返回 400。

**上传附件报「附件只支持 PDF / JPG / JPEG / PNG / WEBP」或「附件不能超过 10MB」**

按提示换文件或压缩后重试；后端同时也配置了 multipart 大小限制。

**下载附件返回 403 / 404**

403 说明当前账号和这条申请无关（只有学生本人、本社团负责人、团委老师、管理员能下载）；404 说明这条申请没有附件，或者 `backend/uploads` 里的文件被删掉了。

**铃铛角标不会实时更新**

消息没有做 WebSocket，只在页面加载、切换路由、打开消息面板时刷新未读数；别人刚操作完需要你刷新页面或切一下路由才能看到。

**收不到消息**

检查接收人是否「启用」且角色/社团匹配：社团消息只发给该社团的启用负责人，团委消息只发给启用的团委老师。消息只保留最近 50 条。

**定时任务没有触发催办 / 升级**

先确认 `TIMEOUT_ENABLED` 不是 false；阈值单位是**分钟**（默认 2880 / 4320）；扫描间隔和首次延迟见 `TIMEOUT_SCAN_INTERVAL_MS` / `TIMEOUT_INITIAL_DELAY_MS`。演示时把阈值改成 2 / 3 分钟后重启后端，或直接把 `updated_at` 回填到阈值之前。

**改了 create_time 但定时任务没反应**

判断用的是 `updated_at`（进入当前状态的时间），请改 `updated_at`，不是 `created_at`。

**催办消息会不会重复发**

不会：发过会置 `reminded = 1`；72h 升级同理置 `escalated = 1`。学生修改重提或申请状态流转时这两个标记会清零，重新计时。

**换了目录后老附件下载不到**

附件路径是相对路径，换了 `UPLOAD_DIR` 或清空了 `uploads` 目录后，老记录会指向不存在的文件。升级或迁移时记得把上传目录一起搬走。

**后端改了代码但页面行为没变**

重启后端进程。Spring Boot 不会热加载 Java 代码。

**前端请求失败**

先确认后端 8080 已启动；不要直接双击打开 `dist/index.html`，要用 `npm run dev` 的地址。

## 安全说明

- 密码目前是明文存储，仅用于教学演示，生产环境必须用 BCrypt 等算法加密。
- 登录态用 `X-User-Id` 请求头模拟，客户端可以伪造；生产环境必须换成 Spring Security + JWT/Session。
- 停用账号（`enabled = 0`）在登录和每次接口调用时都会校验。
- `/api/publicity` 是公开接口，只返回活动名称、申请人、社团、场地、公示时间，不返回驳回意见等内部字段；新增字段时要先确认是否可以公开。
- 附件目前只做扩展名白名单 + 大小限制，没有病毒扫描和内容深度检测；文件保存在本地 `uploads` 目录，生产环境建议换成对象存储 + 私有读 + 签名 URL。
- 超时扫描是单机 `@Scheduled`，多实例部署会重复发送，需要分布式锁或调度中心；默认阈值 48h / 72h，演示通过环境变量改小。
- 分页和历史留痕已经实现；独立审计日志、活动归档、附件预览尚未做，保持项目轻量。
