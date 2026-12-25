const state = {
    token: localStorage.getItem("vistula_booking_token") || "",
    user: null,
    rooms: [],
    equipment: [],
    selectedRoomId: null,
    registerMode: false,
    activeTab: "catalog"
};

const el = (id) => document.getElementById(id);

function showBanner(message, type = "ok") {
    const banner = el("status-banner");
    banner.textContent = message;
    banner.className = `banner-alert ${type}`;
}

function clearBanner() {
    el("status-banner").className = "banner-alert hidden";
}

async function apiFetch(path, options = {}) {
    const headers = { "Content-Type": "application/json", ...(options.headers || {}) };
    if (state.token) {
        headers.Authorization = `Bearer ${state.token}`;
    }
    const response = await fetch(path, { ...options, headers });
    if (response.status === 204) {
        return null;
    }
    const data = await response.json().catch(() => ({}));
    if (!response.ok) {
        const msg = data.message || `Request failed (${response.status})`;
        throw new Error(msg);
    }
    return data;
}

function setDefaultSlotWindow() {
    const now = new Date();
    now.setDate(now.getDate() + 1);
    now.setHours(10, 0, 0, 0);
    const end = new Date(now.getTime() + 2 * 60 * 60 * 1000);
    el("booking-start").value = toLocalInputValue(now);
    el("booking-end").value = toLocalInputValue(end);
}

function toLocalInputValue(date) {
    const pad = (n) => String(n).padStart(2, "0");
    return `${date.getFullYear()}-${pad(date.getMonth() + 1)}-${pad(date.getDate())}T${pad(date.getHours())}:${pad(date.getMinutes())}`;
}

function updateSessionUi() {
    const loggedIn = Boolean(state.user);
    el("auth-panel").classList.toggle("hidden", loggedIn);
    el("session-pill").classList.toggle("hidden", !loggedIn);
    el("admin-tab-btn").classList.toggle("hidden", !loggedIn || state.user.role !== "ADMIN");

    if (loggedIn) {
        el("session-user-label").textContent = `${state.user.fullName} (${state.user.studentId})`;
        const roleBadge = el("session-role-badge");
        roleBadge.textContent = state.user.role;
        roleBadge.className = `badge ${state.user.role === "ADMIN" ? "badge-approved" : "badge-pending"}`;
    } else if (state.activeTab === "admin") {
        switchTab("catalog");
    }
}

async function restoreSession() {
    if (!state.token) {
        updateSessionUi();
        return;
    }
    try {
        state.user = await apiFetch("/api/auth/me");
    } catch {
        state.token = "";
        localStorage.removeItem("vistula_booking_token");
        state.user = null;
    }
    updateSessionUi();
}

async function authenticate(username, password, isRegister = false) {
    const payload = isRegister
        ? {
            username,
            password,
            fullName: el("auth-fullname").value.trim(),
            studentId: el("auth-studentid").value.trim()
        }
        : { username, password };

    const endpoint = isRegister ? "/api/auth/register" : "/api/auth/login";
    const result = await apiFetch(endpoint, { method: "POST", body: JSON.stringify(payload) });
    state.token = result.token;
    state.user = result.user;
    localStorage.setItem("vistula_booking_token", result.token);
    updateSessionUi();
    showBanner(`Signed in as ${result.user.fullName} (${result.user.role}).`, "ok");
    await Promise.all([loadRooms(), loadBookings()]);
    if (state.activeTab === "analytics") {
        await loadAnalytics();
    }
}

async function loadRooms() {
    const params = new URLSearchParams();
    const q = el("filter-room-q").value.trim();
    const building = el("filter-room-building").value.trim();
    const cap = el("filter-room-cap").value.trim();
    if (q) params.set("q", q);
    if (building) params.set("building", building);
    if (cap) params.set("minCapacity", cap);

    const queryString = params.toString();
    state.rooms = await apiFetch(`/api/rooms${queryString ? `?${queryString}` : ""}`);
    renderRooms();
    renderRoomSelect();
}

async function loadEquipment() {
    state.equipment = await apiFetch("/api/equipment");
    renderEquipmentPicker();
}

function renderRooms() {
    const container = el("rooms-list");
    el("rooms-count").textContent = `${state.rooms.length} room${state.rooms.length === 1 ? "" : "s"}`;

    if (state.rooms.length === 0) {
        container.innerHTML = `<p class="muted">No rooms match the current filter.</p>`;
        return;
    }

    const isAdmin = state.user?.role === "ADMIN";
    container.innerHTML = "";
    state.rooms.forEach((room) => {
        const card = document.createElement("article");
        card.className = `item-card ${state.selectedRoomId === room.id ? "selected" : ""}`;
        card.innerHTML = `
            <div>
                <span class="mono">${escapeHtml(room.code)}</span>
                <span class="badge ${room.active ? "badge-active" : "badge-inactive"}">${room.active ? "ACTIVE" : "MAINTENANCE"}</span>
                <h3>${escapeHtml(room.name)}</h3>
                <div class="muted">${escapeHtml(room.building)} | ${escapeHtml(room.roomType)} | Capacity: ${room.capacity} seats</div>
            </div>
            <div class="item-actions"></div>
        `;
        const actions = card.querySelector(".item-actions");
        const selectBtn = document.createElement("button");
        selectBtn.type = "button";
        selectBtn.className = "btn btn-secondary";
        selectBtn.textContent = "Select to Book";
        selectBtn.disabled = !room.active;
        selectBtn.addEventListener("click", () => {
            state.selectedRoomId = room.id;
            el("booking-room").value = String(room.id);
            renderRooms();
            el("booking-title").focus();
        });
        actions.appendChild(selectBtn);

        if (isAdmin) {
            const toggleBtn = document.createElement("button");
            toggleBtn.type = "button";
            toggleBtn.className = "btn btn-quiet";
            toggleBtn.textContent = room.active ? "Pause Room" : "Activate";
            toggleBtn.addEventListener("click", () => toggleRoomActive(room.id, !room.active));
            actions.appendChild(toggleBtn);
        }

        container.appendChild(card);
    });
}

function renderRoomSelect() {
    const select = el("booking-room");
    const activeRooms = state.rooms.filter((r) => r.active);
    select.innerHTML = "";
    if (activeRooms.length === 0) {
        const opt = document.createElement("option");
        opt.value = "";
        opt.textContent = "No active rooms available";
        select.appendChild(opt);
        return;
    }
    activeRooms.forEach((r) => {
        const opt = document.createElement("option");
        opt.value = String(r.id);
        opt.textContent = `${r.code} - ${r.name} (${r.capacity} seats)`;
        select.appendChild(opt);
    });
    if (state.selectedRoomId && activeRooms.some((r) => r.id === state.selectedRoomId)) {
        select.value = String(state.selectedRoomId);
    } else {
        state.selectedRoomId = activeRooms[0].id;
    }
}

function renderEquipmentPicker() {
    const picker = el("equipment-picker");
    const items = state.equipment.filter((e) => e.available && e.quantityTotal > 0);
    if (items.length === 0) {
        picker.innerHTML = `<span class="muted">No equipment items configured.</span>`;
        return;
    }
    picker.innerHTML = "";
    items.forEach((item) => {
        const row = document.createElement("div");
        row.className = "equip-option";
        row.innerHTML = `
            <input type="checkbox" id="eq-check-${item.id}" data-equip-id="${item.id}">
            <label for="eq-check-${item.id}">${escapeHtml(item.name)} <span class="muted">(${escapeHtml(item.assetTag)}, max ${item.quantityTotal})</span></label>
            <input type="number" id="eq-qty-${item.id}" min="1" max="${item.quantityTotal}" value="1" aria-label="Quantity for ${escapeHtml(item.name)}">
        `;
        picker.appendChild(row);
    });
}

async function toggleRoomActive(roomId, active) {
    try {
        await apiFetch(`/api/rooms/${roomId}/status`, {
            method: "PATCH",
            body: JSON.stringify({ active })
        });
        await loadRooms();
        showBanner("Room status updated.", "ok");
    } catch (err) {
        showBanner(err.message, "error");
    }
}

async function loadBookings() {
    const container = el("bookings-list");
    if (!state.token) {
        container.innerHTML = `<p class="muted">Sign in above (or click a Demo button) to view reservations and create bookings.</p>`;
        return;
    }

    const params = new URLSearchParams();
    const scope = el("booking-scope-select").value;
    const status = el("booking-status-filter").value;
    if (scope) params.set("scope", scope);
    if (status) params.set("status", status);

    try {
        const bookings = await apiFetch(`/api/bookings?${params.toString()}`);
        renderBookings(bookings);
    } catch (err) {
        container.innerHTML = `<p class="muted">${escapeHtml(err.message)}</p>`;
    }
}

function renderBookings(bookings) {
    const container = el("bookings-list");
    if (bookings.length === 0) {
        container.innerHTML = `<p class="muted">No reservations found for this filter.</p>`;
        return;
    }

    const isAdmin = state.user?.role === "ADMIN";
    container.innerHTML = "";
    bookings.forEach((b) => {
        const card = document.createElement("article");
        card.className = "item-card";
        const equipText = b.equipment.length
            ? b.equipment.map((e) => `${e.name} x${e.quantity}`).join(", ")
            : "No equipment attached";

        card.innerHTML = `
            <div>
                <span class="mono">${escapeHtml(b.roomCode)}</span>
                <span class="badge badge-${b.status.toLowerCase()}">${b.status}</span>
                <h3>${escapeHtml(b.title)}</h3>
                <div class="muted">${formatDateRange(b.startTime, b.endTime)} | ${escapeHtml(b.roomName)}</div>
                <div class="muted">Requester: ${escapeHtml(b.requesterName)} (${escapeHtml(b.studentId)}) | Equipment: ${escapeHtml(equipText)}</div>
            </div>
            <div class="item-actions"></div>
        `;

        const actions = card.querySelector(".item-actions");
        if (isAdmin && b.status === "PENDING") {
            actions.appendChild(actionButton("Approve", "btn-success", () => updateBookingStatus(b.id, "APPROVED")));
            actions.appendChild(actionButton("Reject", "btn-danger", () => updateBookingStatus(b.id, "REJECTED")));
        }

        const isOwner = state.user && b.userId === state.user.id;
        if ((isOwner || isAdmin) && (b.status === "PENDING" || b.status === "APPROVED")) {
            actions.appendChild(actionButton("Cancel", "btn-quiet", () => updateBookingStatus(b.id, "CANCELLED")));
        }
        if (isAdmin || (isOwner && b.status !== "APPROVED")) {
            actions.appendChild(actionButton("Delete", "btn-danger", () => deleteBooking(b.id)));
        }

        container.appendChild(card);
    });
}

function actionButton(label, extraClass, onClick) {
    const btn = document.createElement("button");
    btn.type = "button";
    btn.className = `btn ${extraClass}`;
    btn.textContent = label;
    btn.addEventListener("click", onClick);
    return btn;
}

async function updateBookingStatus(bookingId, status) {
    try {
        await apiFetch(`/api/bookings/${bookingId}/status`, {
            method: "PATCH",
            body: JSON.stringify({ status })
        });
        showBanner(`Booking #${bookingId} marked ${status}.`, "ok");
        await loadBookings();
        if (state.activeTab === "analytics") {
            await loadAnalytics();
        }
    } catch (err) {
        showBanner(err.message, "error");
    }
}

async function deleteBooking(bookingId) {
    try {
        await apiFetch(`/api/bookings/${bookingId}`, { method: "DELETE" });
        showBanner(`Booking #${bookingId} deleted.`, "ok");
        await loadBookings();
    } catch (err) {
        showBanner(err.message, "error");
    }
}

async function loadAnalytics() {
    const kpiStrip = el("analytics-kpis");
    const roomsBody = el("analytics-rooms-body");
    const equipBody = el("analytics-equipment-body");

    if (!state.token) {
        kpiStrip.innerHTML = `<p class="muted">Sign in above to query live SQL utilization analytics.</p>`;
        roomsBody.innerHTML = "";
        equipBody.innerHTML = "";
        return;
    }

    const minUnits = Math.max(1, Number(el("analytics-min-units").value || 1));
    try {
        const report = await apiFetch(`/api/analytics/utilization?minUnits=${minUnits}`);
        const breakdown = report.statusBreakdown || {};
        kpiStrip.innerHTML = `
            <div class="kpi-box"><span class="muted">Total Bookings</span><strong>${report.totalBookings}</strong></div>
            <div class="kpi-box"><span class="muted">Approved</span><strong>${breakdown.APPROVED || 0}</strong></div>
            <div class="kpi-box"><span class="muted">Pending Review</span><strong>${breakdown.PENDING || 0}</strong></div>
            <div class="kpi-box"><span class="muted">Cancelled / Rejected</span><strong>${(breakdown.CANCELLED || 0) + (breakdown.REJECTED || 0)}</strong></div>
        `;

        roomsBody.innerHTML = report.rooms.map((r) => `
            <tr>
                <td><span class="mono">${escapeHtml(r.roomCode)}</span> ${escapeHtml(r.roomName)}</td>
                <td>${escapeHtml(r.building)}</td>
                <td>${r.capacity}</td>
                <td>${r.totalBookings}</td>
                <td>${r.approvedBookings}</td>
                <td>${r.pendingBookings}</td>
                <td class="mono">${r.approvedHours.toFixed(1)} h</td>
            </tr>
        `).join("");

        equipBody.innerHTML = report.equipmentDemand.length
            ? report.equipmentDemand.map((e) => `
                <tr>
                    <td><span class="mono">${escapeHtml(e.assetTag)}</span> ${escapeHtml(e.name)}</td>
                    <td>${escapeHtml(e.category)}</td>
                    <td>${e.quantityTotal}</td>
                    <td>${e.bookingCount}</td>
                    <td class="mono">${e.totalUnitsRequested}</td>
                </tr>
            `).join("")
            : `<tr><td colspan="5" class="muted">No active equipment reservations meet the minimum threshold (${minUnits}).</td></tr>`;
    } catch (err) {
        kpiStrip.innerHTML = `<p class="muted">${escapeHtml(err.message)}</p>`;
    }
}

function switchTab(tabName) {
    state.activeTab = tabName;
    document.querySelectorAll(".nav-tab").forEach((btn) => {
        btn.classList.toggle("active", btn.dataset.tab === tabName);
    });
    document.querySelectorAll(".tab-section").forEach((sec) => {
        sec.classList.toggle("hidden", sec.id !== `tab-${tabName}`);
    });
    if (tabName === "bookings") {
        loadBookings();
    } else if (tabName === "analytics") {
        loadAnalytics();
    }
}

function formatDateRange(startIso, endIso) {
    const start = new Date(startIso);
    const end = new Date(endIso);
    const opts = { month: "short", day: "numeric", hour: "2-digit", minute: "2-digit" };
    return `${start.toLocaleString([], opts)} - ${end.toLocaleTimeString([], { hour: "2-digit", minute: "2-digit" })}`;
}

function escapeHtml(text) {
    return String(text ?? "")
        .replaceAll("&", "&amp;")
        .replaceAll("<", "&lt;")
        .replaceAll(">", "&gt;")
        .replaceAll('"', "&quot;")
        .replaceAll("'", "&#39;");
}

function bindEvents() {
    document.querySelectorAll(".demo-login-btn").forEach((btn) => {
        btn.addEventListener("click", async () => {
            try {
                await authenticate(btn.dataset.user, btn.dataset.pass, false);
            } catch (err) {
                showBanner(err.message, "error");
            }
        });
    });

    el("mode-login-btn").addEventListener("click", () => {
        state.registerMode = false;
        el("mode-login-btn").classList.add("active");
        el("mode-register-btn").classList.remove("active");
        el("register-extra").classList.add("hidden");
        el("auth-submit-btn").textContent = "Sign in";
    });

    el("mode-register-btn").addEventListener("click", () => {
        state.registerMode = true;
        el("mode-register-btn").classList.add("active");
        el("mode-login-btn").classList.remove("active");
        el("register-extra").classList.remove("hidden");
        el("auth-submit-btn").textContent = "Create Student Account";
    });

    el("login-form").addEventListener("submit", async (event) => {
        event.preventDefault();
        try {
            await authenticate(el("auth-username").value, el("auth-password").value, state.registerMode);
        } catch (err) {
            showBanner(err.message, "error");
        }
    });

    el("logout-btn").addEventListener("click", () => {
        state.token = "";
        state.user = null;
        localStorage.removeItem("vistula_booking_token");
        updateSessionUi();
        renderRooms();
        loadBookings();
        showBanner("Signed out.", "ok");
    });

    document.querySelectorAll(".nav-tab").forEach((tab) => {
        tab.addEventListener("click", () => switchTab(tab.dataset.tab));
    });

    el("room-filter-form").addEventListener("submit", (e) => {
        e.preventDefault();
        loadRooms();
    });

    el("filter-room-reset").addEventListener("click", () => {
        el("filter-room-q").value = "";
        el("filter-room-building").value = "";
        el("filter-room-cap").value = "";
        loadRooms();
    });

    el("booking-form").addEventListener("submit", async (e) => {
        e.preventDefault();
        clearBanner();
        if (!state.token) {
            showBanner("Please sign in first (you can use one of the Demo buttons above).", "error");
            return;
        }
        const roomId = Number(el("booking-room").value);
        const startIso = new Date(el("booking-start").value).toISOString();
        const endIso = new Date(el("booking-end").value).toISOString();
        const equipment = [];
        document.querySelectorAll("[data-equip-id]:checked").forEach((cb) => {
            const eqId = Number(cb.dataset.equipId);
            const qty = Number(el(`eq-qty-${eqId}`).value || 1);
            equipment.push({ equipmentId: eqId, quantity: qty });
        });

        try {
            const created = await apiFetch("/api/bookings", {
                method: "POST",
                body: JSON.stringify({
                    roomId,
                    title: el("booking-title").value.trim(),
                    notes: el("booking-notes").value.trim(),
                    startTime: startIso,
                    endTime: endIso,
                    equipment
                })
            });
            el("booking-title").value = "";
            el("booking-notes").value = "";
            document.querySelectorAll("[data-equip-id]:checked").forEach((cb) => { cb.checked = false; });
            showBanner(`Reservation #${created.id} created (${created.status}) for ${created.roomCode}.`, "ok");
            switchTab("bookings");
        } catch (err) {
            showBanner(err.message, "error");
        }
    });

    el("booking-scope-select").addEventListener("change", loadBookings);
    el("booking-status-filter").addEventListener("change", loadBookings);
    el("refresh-bookings-btn").addEventListener("click", loadBookings);
    el("refresh-analytics-btn").addEventListener("click", loadAnalytics);

    el("admin-room-form").addEventListener("submit", async (e) => {
        e.preventDefault();
        try {
            const created = await apiFetch("/api/rooms", {
                method: "POST",
                body: JSON.stringify({
                    code: el("admin-room-code").value,
                    name: el("admin-room-name").value,
                    building: el("admin-room-building").value,
                    capacity: Number(el("admin-room-capacity").value),
                    roomType: el("admin-room-type").value,
                    active: true
                })
            });
            e.target.reset();
            await loadRooms();
            showBanner(`Room ${created.code} added.`, "ok");
        } catch (err) {
            showBanner(err.message, "error");
        }
    });

    el("admin-equip-form").addEventListener("submit", async (e) => {
        e.preventDefault();
        try {
            const created = await apiFetch("/api/equipment", {
                method: "POST",
                body: JSON.stringify({
                    assetTag: el("admin-equip-tag").value,
                    name: el("admin-equip-name").value,
                    category: el("admin-equip-cat").value,
                    quantityTotal: Number(el("admin-equip-qty").value),
                    available: true
                })
            });
            e.target.reset();
            await loadEquipment();
            showBanner(`Equipment ${created.assetTag} added.`, "ok");
        } catch (err) {
            showBanner(err.message, "error");
        }
    });
}

(async function init() {
    setDefaultSlotWindow();
    bindEvents();
    await restoreSession();
    await Promise.all([loadRooms(), loadEquipment()]);
})();
