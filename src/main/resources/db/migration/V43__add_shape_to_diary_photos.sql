-- 일기 사진을 쓸 때 고른 모양. 앱이 사진을 비율에 맞게 잘라 올리고 모양 틀은 앱이 씌운다.
-- 1:1 모양(둥근 정사각형, 각진 정사각형, 동그라미, 하트)은 비율로 구별할 수 없어 따로 저장한다.
-- 예전에 올린 사진과 모양을 보내지 않은 예전 앱의 사진은 비어 있고, 앱이 비율로 추측한다.
alter table diary_photos add column shape varchar(20);
alter table diary_photos add constraint ck_diary_photos_shape check (shape in ('ROUNDED', 'SQUARE', 'CIRCLE', 'PORTRAIT', 'LANDSCAPE', 'HEART'));
