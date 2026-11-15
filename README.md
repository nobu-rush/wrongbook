# 错题本（Java 控制台版 v0.1）

内存版错题本：用 `ArrayList` 保存数据，不依赖数据库。支持录入、查看、按编号查询、按科目统计和删除。

## 功能

- 录入错题（科目、题目、答案，自动分配编号）
- 查看全部错题
- 按编号查询
- 按科目统计数量（按科目首次出现顺序）
- 按编号删除

## 目录结构

```text
src/com/zry/wrongbook
├─ entity/      Question、WrongBookItem（只装数据）
├─ repository/  QuestionBook、WrongBookRepository（内存存储）
├─ service/     WrongBookService（校验、编号、统计、删除）
├─ ui/          WrongBookApp（正式菜单）、Main 和两个 Demo（演示）
└─ util/        IdGenerator（自增编号）
```

## 运行

在 VS Code 里打开 `ui/WrongBookApp.java`，点 `main` 上方的 Run；或在项目根目录执行：

```powershell
javac -encoding UTF-8 -d bin (Get-ChildItem -Recurse -Filter *.java src | ForEach-Object FullName)
java -Dstdout.encoding=UTF-8 -cp bin com.zry.wrongbook.ui.WrongBookApp
```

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
