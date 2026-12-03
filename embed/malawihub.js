(function () {
  "use strict";
  var script = document.currentScript;
  if (!script) return;
  var host = "https://malawihub.pages.dev";
  var frameUrl = host + "/embed/widget.html";
  var theme = script.getAttribute("data-theme") === "dark" ? "dark" : "light";
  var title = script.getAttribute("data-title") || "MalawiHub learning resources and tools";
  var height = Math.max(320, Math.min(900, parseInt(script.getAttribute("data-height") || "560", 10) || 560));
  var frame = document.createElement("iframe");
  frame.src = frameUrl + "?theme=" + encodeURIComponent(theme);
  frame.title = title;
  frame.loading = "lazy";
  frame.referrerPolicy = "strict-origin-when-cross-origin";
  frame.setAttribute("sandbox", "allow-scripts allow-same-origin allow-popups allow-popups-to-escape-sandbox");
  frame.style.cssText = "display:block;width:100%;height:" + height + "px;border:0;border-radius:14px;background:#fff;max-width:100%;";
  var mount = document.createElement("div");
  mount.className = "malawihub-embed";
  mount.style.cssText = "width:100%;max-width:100%;";
  mount.appendChild(frame);
  script.parentNode.insertBefore(mount, script.nextSibling);
  window.addEventListener("message", function (event) {
    if (event.origin !== host || event.source !== frame.contentWindow) return;
    var data = event.data;
    if (!data || data.type !== "malawihub-widget-height") return;
    var next = Number(data.height);
    if (Number.isFinite(next) && next >= 240 && next <= 1600) frame.style.height = Math.ceil(next) + "px";
  });
}());