-- 错题本数据库初始化脚本（MySQL 5.7+ / 8.0）
-- 字符集统一 utf8mb4，避免中文乱码。

CREATE DATABASE IF NOT EXISTS wrongbook
    DEFAULT CHARACTER SET utf8mb4
    DEFAULT COLLATE utf8mb4_unicode_ci;

USE wrongbook;

CREATE TABLE IF NOT EXISTS wrong_book (
    id          BIGINT       NOT NULL AUTO_INCREMENT COMMENT '错题编号',
    subject     VARCHAR(50)  NOT NULL                COMMENT '科目，如 数学、英语、Java',
    question    VARCHAR(500) NOT NULL                COMMENT '题目',
    answer      VARCHAR(500) NOT NULL                COMMENT '正确答案',
    wrong_count INT          NOT NULL DEFAULT 1      COMMENT '做错次数',
    PRIMARY KEY (id),
    KEY idx_subject (subject)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_unicode_ci
  COMMENT = '错题本';

-- 示例：插入一条错题（id 由数据库自增，不需要手写）
-- 用 NOT EXISTS 防止脚本重复执行时插入第二条同样的示例。
INSERT INTO wrong_book (subject, question, answer, wrong_count)
SELECT '数学', '3 的平方是多少？', '9', 1
WHERE NOT EXISTS (
    SELECT 1
    FROM wrong_book
    WHERE subject = '数学'
      AND question = '3 的平方是多少？'
);

-- 示例：查询“数学”科目的全部错题，新录入的排前面
SELECT id, subject, question, answer, wrong_count
FROM wrong_book
WHERE subject = '数学'
ORDER BY id DESC;
