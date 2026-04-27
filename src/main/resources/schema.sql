-- 学生表
CREATE TABLE IF NOT EXISTS student (
    id INT AUTO_INCREMENT PRIMARY KEY,
    name VARCHAR(100) NOT NULL,
    age INT,
    gender VARCHAR(10),
    email VARCHAR(100)
);

-- 成绩表
CREATE TABLE IF NOT EXISTS score (
    id INT AUTO_INCREMENT PRIMARY KEY,
    student_id INT NOT NULL,
    subject VARCHAR(50) NOT NULL,
    score DECIMAL(5,2),
    exam_date DATE,
    FOREIGN KEY (student_id) REFERENCES student(id)
);

-- 插入测试数据
INSERT INTO student (name, age, gender, email) VALUES 
('张三', 20, '男', 'zhangsan@example.com'),
('李四', 21, '女', 'lisi@example.com'),
('王五', 19, '男', 'wangwu@example.com');

INSERT INTO score (student_id, subject, score, exam_date) VALUES 
(1, '数学', 85.5, '2024-01-15'),
(1, '英语', 92.0, '2024-01-16'),
(2, '数学', 78.0, '2024-01-15'),
(2, '英语', 88.5, '2024-01-16'),
(3, '数学', 95.0, '2024-01-15'),
(3, '英语', 76.0, '2024-01-16');
