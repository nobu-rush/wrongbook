# 错题本（Maven 版 v0.1）

内存版错题本：用 `ArrayList` 保存数据，不依赖数据库。支持录入、查看、按编号查询、按科目统计和删除。

## 环境要求

- JDK 25（`java -version` 确认）
- Maven 3.9+（可选）。项目自带 Maven Wrapper，没装 Maven 也能构建

## 功能

- 录入错题（科目、题目、答案，自动分配编号）
- 查看全部错题
- 按编号查询
- 按科目统计数量（按科目首次出现顺序）
- 按编号删除

## 目录结构

```text
wrongbook/
├─ pom.xml
├─ mvnw / mvnw.cmd          Maven Wrapper（首次运行自动下载 Maven）
├─ .mvn/wrapper/            Wrapper 配置
├─ src/main/java/com/zry/wrongbook/
│  ├─ entity/      Question、WrongBookItem（只装数据）
│  ├─ repository/  QuestionBook、WrongBookRepository（内存存储）
│  ├─ service/     WrongBookService（校验、编号、统计、删除）
│  ├─ ui/          WrongBookApp（正式菜单）、Main 和两个 Demo（演示）
│  └─ util/        IdGenerator（自增编号）
├─ docs/           学习笔记与运行日志
└─ .vscode/        VS Code 工作区配置
```

## 构建与运行

在项目根目录（`pom.xml` 所在目录）执行。第一次运行 Wrapper 会自动下载 Maven 3.9.11 到本机缓存。

Windows PowerShell：

```powershell
.\mvnw.cmd clean package
java -Dstdout.encoding=UTF-8 -jar target/wrongbook-0.1.0.jar
```

macOS / Linux / Git Bash：

```bash
./mvnw clean package
java -Dstdout.encoding=UTF-8 -jar target/wrongbook-0.1.0.jar
```

如果本机已经装了 Maven 3.9+，把 `.\mvnw.cmd` 换成 `mvn` 也可以。

`clean package` 会把源码编译到 `target/classes`，并打出可执行 jar `target/wrongbook-0.1.0.jar`（主类 `com.zry.wrongbook.ui.WrongBookApp`）。

运行其它演示类（不打包）：

```bash
java -Dstdout.encoding=UTF-8 -cp target/classes com.zry.wrongbook.ui.StepTwoDemo
java -Dstdout.encoding=UTF-8 -cp target/classes com.zry.wrongbook.ui.CountByTagDemo
java -Dstdout.encoding=UTF-8 -cp target/classes com.zry.wrongbook.ui.Main
```

> Windows 控制台默认编码可能不是 UTF-8，`-Dstdout.encoding=UTF-8` 用来保证中文正常显示；PowerShell 里如果仍乱码，可先执行 `chcp 65001`。

VS Code：安装 Extension Pack for Java 后打开项目根目录，等 Maven 导入完成（右下角进度结束），再运行 `WrongBookApp` 的 `main`。IDEA 直接打开 `pom.xml` 即可自动识别为 Maven 项目。

## 演示入口

| 类 | 演示内容 |
| --- | --- |
| `ui/WrongBookApp` | 正式控制台程序（菜单 1-5、0 退出） |
| `ui/Main` | 集合版录入 5 条、打印、按编号查询 |
| `ui/StepTwoDemo` | 增强 for 删除引发 CME、Iterator.remove 正确删除、导入按编号去重 |
| `ui/CountByTagDemo` | HashMap + merge 按标签统计，结果按字典序输出 |

## 说明

- `Question*` 是集合练习代码，`WrongBook*` 是分层版本；两者都保留用于对照学习。
- 编号由 `QuestionBook.nextId` / `IdGenerator.nextId()` 生成，进程重启后从 1 开始（内存版）。
- 统计排序：按科目统计用插入顺序，按标签统计用字符串码点顺序（不是拼音）。
