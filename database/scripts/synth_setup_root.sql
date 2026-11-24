-- TASK-015: one-time setup of the isolated synthetic database. Run as a MySQL admin (root)
-- in YOUR OWN session. Replace CHANGE_ME before running; never commit the real password.
--   mysql -u root -p < database/scripts/synth_setup_root.sql
-- Creates only a NEW schema `gamehub_synth` and a dedicated account; it touches no existing database.
CREATE DATABASE IF NOT EXISTS gamehub_synth CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
CREATE USER IF NOT EXISTS 'gamehub_synth'@'localhost' IDENTIFIED BY 'CHANGE_ME';
GRANT ALL PRIVILEGES ON gamehub_synth.* TO 'gamehub_synth'@'localhost';
