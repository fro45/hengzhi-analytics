(function (global) {
  async function api(path, options) {
    const opts = Object.assign({ credentials: "same-origin" }, options || {});
    opts.headers = Object.assign({}, opts.headers || {});
    if (opts.body && !(opts.body instanceof FormData) && !opts.headers["Content-Type"]) {
      opts.headers["Content-Type"] = "application/json";
    }
    const res = await fetch(path, opts);
    if (res.status === 401) {
      if (!location.pathname.endsWith("/login.html") && location.pathname !== "/") {
        location.href = "/login.html";
      }
      throw new Error("未登录或会话已过期");
    }
    const contentType = res.headers.get("content-type") || "";
    if (contentType.includes("application/json")) {
      const data = await res.json();
      if (!res.ok) {
        throw new Error(data.message || "请求失败");
      }
      return data;
    }
    if (!res.ok) {
      throw new Error("请求失败");
    }
    return res;
  }

  function formatMoney(value) {
    return Number(value || 0).toLocaleString("zh-CN", { minimumFractionDigits: 2, maximumFractionDigits: 2 });
  }

  function formatDateInput(date) {
    const y = date.getFullYear();
    const m = String(date.getMonth() + 1).padStart(2, "0");
    const d = String(date.getDate()).padStart(2, "0");
    return y + "-" + m + "-" + d;
  }

  function defaultRange() {
    const to = new Date();
    const from = new Date();
    from.setDate(to.getDate() - 29);
    return { from: formatDateInput(from), to: formatDateInput(to) };
  }

  function quickRange(kind) {
    const today = new Date();
    const to = formatDateInput(today);
    if (kind === "7") {
      const from = new Date(today.getFullYear(), today.getMonth(), today.getDate() - 6);
      return { from: formatDateInput(from), to: to };
    }
    if (kind === "month") {
      const from = new Date(today.getFullYear(), today.getMonth(), 1);
      return { from: formatDateInput(from), to: to };
    }
    const from = new Date(today.getFullYear(), today.getMonth(), today.getDate() - 29);
    return { from: formatDateInput(from), to: to };
  }

  function markQuickRange(containerId, from, to) {
    const container = document.getElementById(containerId);
    if (!container) return;
    container.querySelectorAll(".chip").forEach(function (btn) {
      const r = quickRange(btn.getAttribute("data-range"));
      btn.classList.toggle("active", r.from === from && r.to === to);
    });
  }

  function escapeHtml(value) {
    return String(value == null ? "" : value).replace(/[&<>"']/g, function (c) {
      return { "&": "&amp;", "<": "&lt;", ">": "&gt;", '"': "&quot;", "'": "&#39;" }[c];
    });
  }

  function isDateText(value) {
    if (!/^\d{4}-\d{2}-\d{2}$/.test(value || "")) return false;
    const parts = value.split("-").map(Number);
    const date = new Date(parts[0], parts[1] - 1, parts[2]);
    return date.getFullYear() === parts[0] && date.getMonth() === parts[1] - 1 && date.getDate() === parts[2];
  }

  function requireDate(value, label) {
    if (!isDateText(value)) {
      throw new Error((label || "日期") + "请按年-月-日填写，例如 2026-12-20");
    }
    return value;
  }

  async function requireUser() {
    return api("/api/auth/me");
  }

  function renderShell(active, user) {
    const adminLink = user.role === "ADMIN"
      ? '<a href="/stores.html" class="' + (active === "stores" ? "active" : "") + '">门店维护</a>'
      : "";
    const sidebar = document.getElementById("sidebar");
    sidebar.innerHTML =
      '<div><div class="logo">衡知</div><div class="sub">经营分析 · 内部数据</div></div>' +
      '<nav class="nav">' +
      '<a href="/dashboard.html" class="' + (active === "dashboard" ? "active" : "") + '">经营看板</a>' +
      '<a href="/collect.html" class="' + (active === "collect" ? "active" : "") + '">数据采集</a>' +
      '<a href="/reconcile.html" class="' + (active === "reconcile" ? "active" : "") + '">日报核对</a>' +
      '<a href="/clean.html" class="' + (active === "clean" ? "active" : "") + '">数据清洗</a>' +
      adminLink +
      "</nav>" +
      '<div class="userbox"><strong>' + user.displayName + "</strong>" +
      (user.role === "ADMIN" ? "管理员" : "分析员") +
      '<div style="margin-top:10px"><button class="btn secondary" id="logoutBtn" type="button">退出登录</button></div></div>';
    document.getElementById("logoutBtn").onclick = async function () {
      await api("/api/auth/logout", { method: "POST" });
      location.href = "/login.html";
    };
  }

  global.HengzhiApp = { api, formatMoney, formatDateInput, defaultRange, quickRange, markQuickRange, escapeHtml, isDateText, requireDate, requireUser, renderShell };
})(window);
