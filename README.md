# 静享自习室——校园自习空间预约管理系统

面向学生和自习室管理员的 Spring Boot + MyBatis 校园空间预约系统。当前版本实现 MVP：学生登录/注册、实时座位图、预约/取消、15 分钟未签到自动释放、二维码房间签到、签退、信用分提醒，以及管理员空间/座位/预约记录管理。

## 运行

**在线使用：** [selfstudyroom.qirin.love](https://selfstudyroom.qirin.love/)（学生自行注册）。**本地答辩：** 在 [v1.0.0 发布页](https://github.com/LiuAndIce/selfStudyRoom/releases/tag/v1.0.0) 的 Assets 下载 `quiet-study-1.0.0.jar`，放进空文件夹。安装 JDK 17 后，在该目录运行：

```powershell
java -jar quiet-study-1.0.0.jar
```

浏览器打开 `http://127.0.0.1:8096`。首次启动会在当前目录创建 H2 数据库。**仅限本地新建演示库**：学生 `student01 / StudyRoom2026`，管理员 `admin / DeskAdmin2026`。线上管理员使用独立密码。GitHub 仓库由 [LiuAndIce](https://github.com/LiuAndIce) 维护：[LiuAndIce/selfStudyRoom](https://github.com/LiuAndIce/selfStudyRoom)。GitHub 账号不用于登录自习室。

## 给第一次接手项目的同学

| 想做什么 | 从这里开始 |
|---|---|
| 跑通学生和管理员的操作 | [使用教程](docs/使用教程.md) |
| 准备五分钟演示和老师提问 | [答辩讲解稿](docs/答辩讲解稿.md) |
| 看数据库关系、座位界面和权限设计 | [项目技术报告](项目技术报告.md) |
| 核对线上环境、排查访问问题 | [部署运维](docs/部署运维.md) |
| 下载源码或可运行 JAR | [GitHub Releases](https://github.com/LiuAndIce/selfStudyRoom/releases) |

## 五分钟演示

1. 先选演示方式：单机沿用默认启动命令；若使用手机，在预约前停止旧实例，以 `java -jar quiet-study-1.0.0.jar --server.address=0.0.0.0` 启动。手机、电脑连接同一可信网络，均访问 `http://电脑局域网IP:8096`。不要在公共网络暴露演示账号。
2. 学生选 A 区的 A-23、2 小时，点击“确认预约”。管理员在另一个浏览器会话登录，在相同空间点“展示本空间签到码”。
3. 签到二选一：单机复制二维码下方凭证，在学生预约记录点“签到”；或用手机系统相机扫码，在链接页以预约账号确认。房间码有效两分钟。
4. 学生点“签退”，管理员刷新后可看到记录为已结束、座位重新开放。

可选超时验证：另做一笔预约不签到，满 15 分钟后查看失约记录和信用分。

## 从源码构建与 MySQL 配置

在项目根目录执行 `mvn clean package`，运行 `java -jar target/quiet-study-1.0.0.jar`。`mvn test` 独立执行内存库测试。MySQL 8 请先创建 UTF-8 空库，授予项目账号建表和读写权限；设置 `DB_URL=jdbc:mysql://localhost:3306/quiet_study`、`DB_USERNAME`、`DB_PASSWORD` 以及至少 12 位的 `STUDY_ADMIN_PASSWORD` 后，用 `--spring.profiles.active=mysql` 启动。脚本自动初始化，学生自行注册。此配置未在真实 MySQL 服务器上实测。正式部署需另行配置 HTTPS、校园认证及备份。

## 业务规则

- 学生一次只能有一笔有效预约；同一座位不能同时被两人预约。
- 预约从提交时开始计时，15 分钟未签到自动变为“超时未到”，释放座位并扣 5 分信用分。
- 到场签到需要对应空间的短时二维码凭证；签退后座位再次可预约。
- 管理员可以新增空间/座位、启用或停用座位、查看全校记录并展示空间二维码。已有历史记录的座位建议停用，不直接删除。

## 目录

- `src/main/java`：Spring Boot、Controller、Service、MyBatis Mapper。
- `src/main/resources/static`：学生端/管理端页面。
- `src/main/resources/schema.sql`：H2/MySQL 兼容表结构。
- `src/test/java`：10 项自动化验收测试。
- `《JavaEE框架技术》课程设计报告-静享自习室.docx`：按西亚斯模板排版的课程设计报告。

## 接口

`POST /api/login`、`POST /api/register`、`GET /api/board`、`POST /api/bookings`、`POST /api/bookings/{id}/checkin`、`POST /api/bookings/{id}/checkout`、`POST /api/bookings/{id}/cancel`；管理员接口位于 `/api/admin/**`。


## 简单介绍

### 学生端功能

学生登录后看到的是“自习座位图”，可以：

- 查看自习空间和座位状态
- 选择空闲座位
- 选择 30 分钟、1 小时、2 小时或 3 小时
- 提交预约
- 在预约记录中签到
- 扫描管理员展示的空间二维码完成签到
- 签退
- 取消尚未完成的预约
- 查看自己的预约记录
- 查看信用分和失约次数

### 系统规则包括：

- 一名学生同时只能有一笔有效预约
- 预约成功后 15 分钟内必须签到
- 超过 15 分钟未签到会自动释放座位
- 超时未到会扣除 5 分信用分
- 签退后座位恢复为可预约状态

### 管理员端功能

管理员登录后页面标题会变成“空间管理台”，主要区别是：

- 可以查看空间使用率和空闲座位数量
- 可以查看全校预约记录，而不只是自己的记录
- 可以看到每条记录对应的学生账号
- 可以停用座位
- 可以启用座位
- 可以删除座位
- 可以新增座位
- 可以新增自习空间
- 可以展示某个空间的签到二维码
- 可以结束正在使用中的预约

管理员不需要通过另一个后台网址登录，前端会根据返回的角色字段判断：

ADMIN   -> 管理员视图
STUDENT -> 学生视图

前端代码中也能看到权限分流：

const admin = data.user.role === 'ADMIN';

管理员接口统一位于：

/api/admin/**

普通学生调用这些接口会被拒绝。

当前部署状态

部署时使用了：

- Spring Boot 3.3.5
- MyBatis
- H2 文件数据库
- Docker
- Nginx
- HTTPS
- 域名 selfstudyroom.qirin.love



