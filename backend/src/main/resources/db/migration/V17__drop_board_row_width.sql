-- INC-12d: every row is as wide as its board (INC-12c), so the widths saved by INC-11b are deleted, as the owner asked.
ALTER TABLE board_row DROP COLUMN content_width;
