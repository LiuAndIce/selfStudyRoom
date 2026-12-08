INSERT INTO room(id,label) SELECT 'A','图书馆三楼 · 靠窗区' WHERE NOT EXISTS (SELECT 1 FROM room WHERE id='A');
INSERT INTO room(id,label) SELECT 'B','学习中心 · 静读区' WHERE NOT EXISTS (SELECT 1 FROM room WHERE id='B');
