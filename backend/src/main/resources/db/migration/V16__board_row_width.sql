-- INC-11b: a row may have its own width (full, normal, or narrow). NULL means the board's, as every row was before.
ALTER TABLE board_row ADD COLUMN content_width TEXT;
