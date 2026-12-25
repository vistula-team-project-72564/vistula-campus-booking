INSERT INTO cb_rooms (code, name, building, capacity, room_type, active)
SELECT 'A-104', 'Multimedia Lecture Room A-104', 'Main Building A', 48, 'Lecture Room', TRUE
WHERE NOT EXISTS (SELECT 1 FROM cb_rooms WHERE code = 'A-104');

INSERT INTO cb_rooms (code, name, building, capacity, room_type, active)
SELECT 'B-208', 'Software Engineering Lab B-208', 'Science Wing B', 28, 'Computer Lab', TRUE
WHERE NOT EXISTS (SELECT 1 FROM cb_rooms WHERE code = 'B-208');

INSERT INTO cb_rooms (code, name, building, capacity, room_type, active)
SELECT 'C-112', 'Team Project Pod C-112', 'Library Hub C', 8, 'Study Pod', TRUE
WHERE NOT EXISTS (SELECT 1 FROM cb_rooms WHERE code = 'C-112');

INSERT INTO cb_rooms (code, name, building, capacity, room_type, active)
SELECT 'A-305', 'Cybersecurity & Networks Lab', 'Main Building A', 24, 'Computer Lab', TRUE
WHERE NOT EXISTS (SELECT 1 FROM cb_rooms WHERE code = 'A-305');

INSERT INTO cb_rooms (code, name, building, capacity, room_type, active)
SELECT 'D-015', 'Seminar & Defence Room D-015', 'West Annex D', 16, 'Seminar Room', TRUE
WHERE NOT EXISTS (SELECT 1 FROM cb_rooms WHERE code = 'D-015');

INSERT INTO cb_equipment (asset_tag, name, category, quantity_total, available)
SELECT 'EQ-PROJ-01', '4K Laser Presentation Projector', 'AV Display', 4, TRUE
WHERE NOT EXISTS (SELECT 1 FROM cb_equipment WHERE asset_tag = 'EQ-PROJ-01');

INSERT INTO cb_equipment (asset_tag, name, category, quantity_total, available)
SELECT 'EQ-MIC-02', 'Wireless Dual Microphone Kit', 'Audio', 6, TRUE
WHERE NOT EXISTS (SELECT 1 FROM cb_equipment WHERE asset_tag = 'EQ-MIC-02');

INSERT INTO cb_equipment (asset_tag, name, category, quantity_total, available)
SELECT 'EQ-CAM-03', 'Logitech 4K Conference Camera', 'Video', 3, TRUE
WHERE NOT EXISTS (SELECT 1 FROM cb_equipment WHERE asset_tag = 'EQ-CAM-03');

INSERT INTO cb_equipment (asset_tag, name, category, quantity_total, available)
SELECT 'EQ-DOCK-04', 'USB-C Dual-HDMI Lab Dock', 'Adapters', 10, TRUE
WHERE NOT EXISTS (SELECT 1 FROM cb_equipment WHERE asset_tag = 'EQ-DOCK-04');

INSERT INTO cb_equipment (asset_tag, name, category, quantity_total, available)
SELECT 'EQ-BOARD-05', 'Rolling Glass Whiteboard', 'Workshop', 5, TRUE
WHERE NOT EXISTS (SELECT 1 FROM cb_equipment WHERE asset_tag = 'EQ-BOARD-05');
