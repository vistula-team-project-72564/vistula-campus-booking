-- Practical SQL reference queries used by Vistula Campus Booking (PostgreSQL)

-- 1. Room utilization report (LEFT JOIN keeps unused rooms visible with zero counts)
SELECT r.id,
       r.code,
       r.name,
       r.building,
       r.capacity,
       COUNT(b.id) AS total_bookings,
       COALESCE(SUM(CASE WHEN b.status = 'APPROVED' THEN 1 ELSE 0 END), 0) AS approved_bookings,
       COALESCE(SUM(CASE WHEN b.status = 'PENDING' THEN 1 ELSE 0 END), 0) AS pending_bookings
FROM cb_rooms r
LEFT JOIN cb_bookings b ON b.room_id = r.id
GROUP BY r.id, r.code, r.name, r.building, r.capacity
ORDER BY total_bookings DESC, r.code ASC;

-- 2. Equipment demand leaderboard filtered by HAVING minimum requested units
SELECT e.id,
       e.asset_tag,
       e.name,
       e.category,
       e.quantity_total,
       COUNT(DISTINCT be.booking_id) AS booking_count,
       COALESCE(SUM(be.quantity), 0) AS total_units_requested
FROM cb_equipment e
INNER JOIN cb_booking_equipment be ON be.equipment_id = e.id
INNER JOIN cb_bookings b ON b.id = be.booking_id
WHERE b.status IN ('PENDING', 'APPROVED')
GROUP BY e.id, e.asset_tag, e.name, e.category, e.quantity_total
HAVING COALESCE(SUM(be.quantity), 0) >= 1
ORDER BY total_units_requested DESC, e.asset_tag ASC;

-- 3. Half-open time-window conflict check (indexed via idx_cb_bookings_room_time)
SELECT b.id, b.title, b.start_time, b.end_time, b.status
FROM cb_bookings b
WHERE b.room_id = 1
  AND b.status IN ('PENDING', 'APPROVED')
  AND b.start_time < TIMESTAMP WITH TIME ZONE '2027-01-10T12:00:00Z'
  AND b.end_time > TIMESTAMP WITH TIME ZONE '2027-01-10T10:00:00Z';
