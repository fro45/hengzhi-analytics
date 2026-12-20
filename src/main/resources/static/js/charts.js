(function (global) {
  const COLORS = ["#2f6f6a", "#b5683d", "#3d5a80", "#c0922f", "#6b4c7a", "#4f7c5a"];

  function el(name, attrs) {
    const node = document.createElementNS("http://www.w3.org/2000/svg", name);
    Object.entries(attrs || {}).forEach(([k, v]) => node.setAttribute(k, v));
    return node;
  }

  function clear(svg) {
    while (svg.firstChild) svg.removeChild(svg.firstChild);
  }

  function money(n) {
    return Number(n || 0).toLocaleString("zh-CN", { minimumFractionDigits: 0, maximumFractionDigits: 0 });
  }

  function lineChart(svg, points) {
    clear(svg);
    const width = 720;
    const height = 280;
    svg.setAttribute("viewBox", "0 0 " + width + " " + height);
    const pad = { l: 54, r: 16, t: 18, b: 36 };
    const innerW = width - pad.l - pad.r;
    const innerH = height - pad.t - pad.b;
    const values = (points || []).map((p) => Number(p.amount || 0));
    const max = Math.max(1, ...values);
    const niceMax = Math.ceil(max / 100) * 100 || 1;

    for (let i = 0; i <= 4; i++) {
      const y = pad.t + (innerH * i) / 4;
      svg.appendChild(el("line", { x1: pad.l, y1: y, x2: width - pad.r, y2: y, stroke: "#e4ddd2", "stroke-width": 1 }));
      const label = el("text", { x: pad.l - 8, y: y + 4, "text-anchor": "end", fill: "#6b7b83", "font-size": 11 });
      label.textContent = money(niceMax * (1 - i / 4));
      svg.appendChild(label);
    }

    if (!points || points.length === 0) {
      const empty = el("text", { x: width / 2, y: height / 2, "text-anchor": "middle", fill: "#6b7b83" });
      empty.textContent = "所选区间暂无销售数据";
      svg.appendChild(empty);
      return;
    }

    const step = points.length === 1 ? innerW : innerW / (points.length - 1);
    const coords = points.map((p, i) => {
      const x = pad.l + step * i;
      const y = pad.t + innerH - (Number(p.amount || 0) / niceMax) * innerH;
      return [x, y];
    });
    const d = coords.map((c, i) => (i === 0 ? "M" : "L") + c[0] + " " + c[1]).join(" ");
    const area = d + " L" + coords[coords.length - 1][0] + " " + (pad.t + innerH) + " L" + coords[0][0] + " " + (pad.t + innerH) + " Z";
    svg.appendChild(el("path", { d: area, fill: "rgba(47,111,106,0.12)" }));
    svg.appendChild(el("path", { d: d, fill: "none", stroke: "#2f6f6a", "stroke-width": 2.4 }));
    coords.forEach((c) => {
      svg.appendChild(el("circle", { cx: c[0], cy: c[1], r: 2.6, fill: "#163843" }));
    });

    const ticks = Math.min(6, points.length);
    for (let i = 0; i < ticks; i++) {
      const idx = ticks === 1 ? 0 : Math.round((i * (points.length - 1)) / (ticks - 1));
      const x = coords[idx][0];
      const label = el("text", { x: x, y: height - 12, "text-anchor": "middle", fill: "#6b7b83", "font-size": 11 });
      label.textContent = String(points[idx].date).slice(5);
      svg.appendChild(label);
    }
  }

  function barChart(svg, rows, emptyText) {
    clear(svg);
    const width = 720;
    const height = 280;
    svg.setAttribute("viewBox", "0 0 " + width + " " + height);
    const data = rows || [];
    if (data.length === 0) {
      const empty = el("text", { x: width / 2, y: height / 2, "text-anchor": "middle", fill: "#6b7b83" });
      empty.textContent = emptyText || "暂无门店排行";
      svg.appendChild(empty);
      return;
    }
    const pad = { l: 128, r: 70, t: 12, b: 12 };
    const max = Math.max(1, ...data.map((r) => Number(r.amount || 0)));
    const rowH = (height - pad.t - pad.b) / data.length;
    // 只有少数几行（例如只筛了一家门店）时限制柱子高度，避免柱子被拉成整块色块
    const barH = Math.min(Math.max(12, rowH - 16), 34);
    data.forEach((row, i) => {
      const y = pad.t + i * rowH + (rowH - barH) / 2;
      const barW = ((width - pad.l - pad.r) * Number(row.amount || 0)) / max;
      const name = el("text", { x: pad.l - 10, y: y + barH / 2 + 4, "text-anchor": "end", fill: "#1b2a32", "font-size": 12 });
      name.textContent = row.storeName;
      svg.appendChild(name);
      svg.appendChild(el("rect", {
        x: pad.l, y: y, width: Math.max(2, barW), height: barH,
        fill: COLORS[i % COLORS.length], rx: 3
      }));
      const val = el("text", { x: pad.l + barW + 8, y: y + barH / 2 + 4, fill: "#5d6d76", "font-size": 12 });
      val.textContent = money(row.amount);
      svg.appendChild(val);
    });
  }

  function donutChart(svg, rows) {
    clear(svg);
    const width = 420;
    const height = 280;
    svg.setAttribute("viewBox", "0 0 " + width + " " + height);
    const data = (rows || []).filter((r) => Number(r.amount) > 0);
    const total = data.reduce((s, r) => s + Number(r.amount || 0), 0);
    const cx = 130;
    const cy = 140;
    const r = 78;
    const ir = 48;
    if (total <= 0) {
      const empty = el("text", { x: width / 2, y: height / 2, "text-anchor": "middle", fill: "#6b7b83" });
      empty.textContent = "暂无品类数据";
      svg.appendChild(empty);
      return;
    }
    let angle = -Math.PI / 2;
    data.forEach((row, i) => {
      const slice = (Number(row.amount) / total) * Math.PI * 2;
      const a2 = angle + slice;
      const large = slice > Math.PI ? 1 : 0;
      const x1 = cx + r * Math.cos(angle);
      const y1 = cy + r * Math.sin(angle);
      const x2 = cx + r * Math.cos(a2);
      const y2 = cy + r * Math.sin(a2);
      const ix1 = cx + ir * Math.cos(a2);
      const iy1 = cy + ir * Math.sin(a2);
      const ix2 = cx + ir * Math.cos(angle);
      const iy2 = cy + ir * Math.sin(angle);
      const d = ["M", x1, y1, "A", r, r, 0, large, 1, x2, y2, "L", ix1, iy1, "A", ir, ir, 0, large, 0, ix2, iy2, "Z"].join(" ");
      svg.appendChild(el("path", { d: d, fill: COLORS[i % COLORS.length] }));
      angle = a2;
    });
    const center = el("text", { x: cx, y: cy + 4, "text-anchor": "middle", fill: "#163843", "font-size": 13 });
    center.textContent = "品类构成";
    svg.appendChild(center);
    data.forEach((row, i) => {
      const y = 48 + i * 28;
      svg.appendChild(el("rect", { x: 250, y: y - 10, width: 12, height: 12, fill: COLORS[i % COLORS.length], rx: 2 }));
      const label = el("text", { x: 270, y: y, fill: "#1b2a32", "font-size": 12 });
      const pct = ((Number(row.ratio || 0) * 100) || ((Number(row.amount) / total) * 100)).toFixed(1);
      label.textContent = row.category + "  " + pct + "%";
      svg.appendChild(label);
    });
  }

  global.HengzhiCharts = { lineChart, barChart, donutChart };
})(window);
