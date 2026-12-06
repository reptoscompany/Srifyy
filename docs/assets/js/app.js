/* ==========================================================================
   SRIFYY — site behaviour
   Vanilla JavaScript. No dependencies, no tracking, no third-party calls
   beyond the public GitHub Releases API when a release panel is present.
   ========================================================================== */
(function () {
  "use strict";

  var root = document.documentElement;
  root.classList.add("js");

  var reduceMotion = window.matchMedia("(prefers-reduced-motion: reduce)");

  /* ---------- Header ---------------------------------------------------- */
  function initHeader() {
    var header = document.querySelector("[data-header]");
    if (!header) return;

    var ticking = false;

    function update() {
      header.classList.toggle("is-scrolled", window.scrollY > 12);
      ticking = false;
    }

    window.addEventListener(
      "scroll",
      function () {
        if (!ticking) {
          ticking = true;
          window.requestAnimationFrame(update);
        }
      },
      { passive: true }
    );

    update();
  }

  /* ---------- Mobile navigation ----------------------------------------- */
  function initMobileNav() {
    var toggle = document.querySelector("[data-nav-toggle]");
    var panel = document.querySelector("[data-mobile-nav]");
    var header = document.querySelector("[data-header]");
    if (!toggle || !panel) return;

    function setOpen(open) {
      toggle.setAttribute("aria-expanded", String(open));
      toggle.setAttribute("aria-label", open ? "Close menu" : "Open menu");
      panel.classList.toggle("is-open", open);
      panel.hidden = !open;
      document.body.classList.toggle("nav-open", open);
      if (header) header.classList.toggle("is-open", open);

      var icon = toggle.querySelector("use");
      if (icon) {
        var sprite = (icon.getAttribute("href") || "").split("#")[0];
        icon.setAttribute("href", sprite + (open ? "#i-close" : "#i-menu"));
      }

      if (open) {
        var first = panel.querySelector("a, button");
        if (first) first.focus({ preventScroll: true });
      }
    }

    panel.hidden = true;

    toggle.addEventListener("click", function () {
      setOpen(toggle.getAttribute("aria-expanded") !== "true");
    });

    panel.querySelectorAll("a").forEach(function (link) {
      link.addEventListener("click", function () {
        setOpen(false);
      });
    });

    document.addEventListener("keydown", function (event) {
      if (event.key === "Escape" && toggle.getAttribute("aria-expanded") === "true") {
        setOpen(false);
        toggle.focus();
      }
    });

    window.addEventListener("resize", function () {
      if (window.innerWidth > 900 && toggle.getAttribute("aria-expanded") === "true") {
        setOpen(false);
      }
    });
  }

  /* ---------- Scroll reveal --------------------------------------------- */
  function initReveal() {
    var items = document.querySelectorAll("[data-reveal]");
    if (!items.length) return;

    function revealAll() {
      items.forEach(function (item) {
        item.classList.add("is-visible");
      });
    }

    if (reduceMotion.matches || !("IntersectionObserver" in window)) {
      revealAll();
      return;
    }

    /* Hide only once the controller is ready. If this script never runs,
       the stylesheet leaves every section visible. */
    document.documentElement.classList.add("reveal-ready");

    var observer = new IntersectionObserver(
      function (entries) {
        entries.forEach(function (entry) {
          /* Reveal anything in view, and anything the reader has scrolled past
             (for example after an anchor jump or a restored scroll position). */
          if (!entry.isIntersecting && entry.boundingClientRect.top >= 0) return;
          entry.target.classList.add("is-visible");
          observer.unobserve(entry.target);
        });
      },
      { rootMargin: "0px 0px -8% 0px", threshold: 0.08 }
    );

    items.forEach(function (item) {
      observer.observe(item);
    });

    /* Fail-safe: a reader who never scrolls, a print view or a full-page
       capture must still see the whole page. Sections the observer already
       revealed keep their state; the rest appear after the intro animation. */
    window.setTimeout(revealAll, 1800);
  }

  /* ---------- Decorative visualizers ------------------------------------ */
  function initVisualizers() {
    var bars = document.querySelectorAll("[data-visualizer]");
    if (!bars.length) return;

    bars.forEach(function (container) {
      if (container.children.length) return;

      var count = Number(container.getAttribute("data-bars")) || 30;
      var wave = container.hasAttribute("data-wave");
      var fragment = document.createDocumentFragment();

      for (var i = 0; i < count; i += 1) {
        var bar = document.createElement("i");
        var t = i / Math.max(1, count - 1);

        if (wave) {
          var envelope = Math.sin(Math.PI * t);
          var ripple = 0.5 + 0.5 * Math.sin(i * 1.37 + 0.6);
          var height = 10 + envelope * (44 + ripple * 46);
          bar.style.height = height.toFixed(1) + "%";
        } else {
          var seed = Math.sin(i * 12.9898) * 43758.5453;
          var random = seed - Math.floor(seed);
          bar.style.height = (18 + random * 76).toFixed(1) + "%";
          bar.style.animationDelay = (-random * 1.4).toFixed(2) + "s";
          bar.style.animationDuration = (0.75 + random * 1.15).toFixed(2) + "s";
        }

        fragment.appendChild(bar);
      }

      container.appendChild(fragment);
    });
  }

  /* ---------- Latest release -------------------------------------------- */
  var REPO = "reptoscompany/Srifyy";
  var API_URL = "https://api.github.com/repos/" + REPO + "/releases/latest";
  var RELEASES_URL = "https://github.com/" + REPO + "/releases";
  var releasePromise = null;

  function getLatestRelease(force) {
    if (releasePromise && !force) return releasePromise;

    releasePromise = fetch(API_URL, {
      headers: { Accept: "application/vnd.github+json" },
      cache: "no-store"
    }).then(function (response) {
      if (response.status === 403 || response.status === 429) {
        var remaining = response.headers.get("x-ratelimit-remaining");
        var error = new Error(
          remaining === "0"
            ? "GitHub's public API rate limit has been reached for this network."
            : "GitHub refused the release request."
        );
        error.code = "rate-limit";
        throw error;
      }

      if (!response.ok) {
        var generic = new Error("GitHub returned HTTP " + response.status + ".");
        generic.code = "http";
        throw generic;
      }

      return response.json();
    });

    return releasePromise;
  }

  function formatBytes(bytes) {
    if (!Number.isFinite(bytes) || bytes <= 0) return "Size unavailable";
    var mb = bytes / (1024 * 1024);
    if (mb >= 1000) return (mb / 1024).toFixed(2) + " GB";
    return mb.toFixed(1) + " MB";
  }

  function formatDate(value) {
    if (!value) return "Date unavailable";
    var date = new Date(value);
    if (Number.isNaN(date.getTime())) return "Date unavailable";
    return new Intl.DateTimeFormat("en-GB", {
      day: "numeric",
      month: "long",
      year: "numeric"
    }).format(date);
  }

  function displayVersion(release) {
    var tag = String(release.tag_name || release.name || "").trim();
    return tag || "Latest release";
  }

  function findAsset(release, type, apkAsset) {
    var assets = Array.isArray(release.assets) ? release.assets : [];

    if (type === "apk") {
      var apks = assets.filter(function (asset) {
        var name = (asset && asset.name) || "";
        return /\.apk$/i.test(name) && !/([-_]debug|androidtest)/i.test(name);
      });
      if (!apks.length) return null;

      var tag = String(release.tag_name || "").trim();
      var normalizedTag = tag ? (tag.charAt(0).toLowerCase() === "v" ? tag : "v" + tag) : "";
      var expectedVersioned = normalizedTag ? ("srifyy-" + normalizedTag + ".apk").toLowerCase() : "";

      var versionedMatch = expectedVersioned
        ? apks.find(function (asset) {
            return (asset.name || "").toLowerCase() === expectedVersioned;
          })
        : null;
      if (versionedMatch) return versionedMatch;

      var exact = apks.find(function (asset) {
        return (asset.name || "").toLowerCase() === "srifyy.apk";
      });
      return exact || apks[0];
    }

    if (type === "sha256") {
      var apkName = apkAsset && apkAsset.name ? apkAsset.name.toLowerCase() : "";
      if (apkName) {
        var exactSha = assets.find(function (asset) {
          return (asset && asset.name ? asset.name.toLowerCase() : "") === apkName + ".sha256";
        });
        if (exactSha) return exactSha;
      }
      return (
        assets.find(function (asset) {
          return /\.sha256$/i.test(asset.name || "");
        }) || null
      );
    }

    return null;
  }

  function digestFromRelease(release, apkAsset) {
    var digest = apkAsset && typeof apkAsset.digest === "string" ? apkAsset.digest : "";
    var match = digest.match(/sha256:([a-f0-9]{64})/i);
    if (match) return match[1].toLowerCase();

    var assets = Array.isArray(release.assets) ? release.assets : [];
    var assetDigest = assets
      .map(function (asset) {
        return asset && typeof asset.digest === "string" ? asset.digest : "";
      })
      .map(function (value) {
        var found = value.match(/sha256:([a-f0-9]{64})/i);
        return found ? found[1].toLowerCase() : "";
      })
      .find(Boolean);

    return assetDigest || "";
  }

  function parseChecksumText(text) {
    if (!text) return "";
    var match = String(text).match(/\b([a-f0-9]{64})\b/i);
    return match ? match[1].toLowerCase() : "";
  }

  function readChecksumSidecar(asset) {
    if (!asset || !asset.browser_download_url) return Promise.resolve("");
    return fetch(asset.browser_download_url, { cache: "no-store" })
      .then(function (response) {
        return response.ok ? response.text() : "";
      })
      .then(parseChecksumText)
      .catch(function () {
        return "";
      });
  }

  function setText(scope, selector, value) {
    var node = scope.querySelector(selector);
    if (node) node.textContent = value;
  }

  function setLink(scope, selector, href) {
    var node = scope.querySelector(selector);
    if (node && href) node.href = href;
  }

  /* Minimal, safe Markdown renderer for release notes. */
  function appendInline(parent, text) {
    var pattern = /(`[^`]+`|\*\*[^*]+\*\*|\[[^\]]+\]\(https?:\/\/[^)\s]+\))/g;
    var lastIndex = 0;
    var match;

    while ((match = pattern.exec(text)) !== null) {
      if (match.index > lastIndex) {
        parent.appendChild(document.createTextNode(text.slice(lastIndex, match.index)));
      }

      var token = match[0];

      if (token.charAt(0) === "`") {
        var code = document.createElement("code");
        code.textContent = token.slice(1, -1);
        parent.appendChild(code);
      } else if (token.indexOf("**") === 0) {
        var strong = document.createElement("strong");
        strong.textContent = token.slice(2, -2);
        parent.appendChild(strong);
      } else {
        var parts = token.match(/^\[([^\]]+)\]\((https?:\/\/[^)\s]+)\)$/);
        if (parts) {
          var link = document.createElement("a");
          link.textContent = parts[1];
          link.href = parts[2];
          link.target = "_blank";
          link.rel = "noopener noreferrer";
          parent.appendChild(link);
        } else {
          parent.appendChild(document.createTextNode(token));
        }
      }

      lastIndex = pattern.lastIndex;
    }

    if (lastIndex < text.length) {
      parent.appendChild(document.createTextNode(text.slice(lastIndex)));
    }
  }

  function renderReleaseNotes(container, markdown) {
    container.replaceChildren();
    if (!markdown || !String(markdown).trim()) {
      var empty = document.createElement("p");
      empty.textContent = "This release has no notes.";
      container.appendChild(empty);
      return;
    }

    var lines = String(markdown).replace(/\r\n/g, "\n").split("\n");
    var list = null;
    var paragraph = [];

    function flushParagraph() {
      if (!paragraph.length) return;
      var p = document.createElement("p");
      appendInline(p, paragraph.join(" "));
      container.appendChild(p);
      paragraph = [];
    }

    function flushList() {
      if (!list) return;
      container.appendChild(list);
      list = null;
    }

    lines.forEach(function (raw) {
      var line = raw.trim();

      if (!line) {
        flushParagraph();
        flushList();
        return;
      }

      if (/^#{1,4}\s+/.test(line)) {
        flushParagraph();
        flushList();
        var heading = document.createElement("h4");
        heading.textContent = line.replace(/^#{1,4}\s+/, "");
        heading.style.margin = "16px 0 8px";
        heading.style.fontSize = "0.92rem";
        heading.style.color = "var(--text-soft)";
        container.appendChild(heading);
        return;
      }

      if (/^[-*+]\s+/.test(line)) {
        flushParagraph();
        if (!list) list = document.createElement("ul");
        var item = document.createElement("li");
        appendInline(item, line.replace(/^[-*+]\s+/, ""));
        list.appendChild(item);
        return;
      }

      if (/^\d+[.)]\s+/.test(line)) {
        flushParagraph();
        if (!list) list = document.createElement("ul");
        var numbered = document.createElement("li");
        appendInline(numbered, line.replace(/^\d+[.)]\s+/, ""));
        list.appendChild(numbered);
        return;
      }

      flushList();
      paragraph.push(line);
    });

    flushParagraph();
    flushList();
  }

  function describeReleaseError(error) {
    if (!error) return "The latest release could not be loaded right now.";
    if (error.code === "rate-limit" || error.code === "http") return error.message;
    if (error instanceof TypeError) {
      return "GitHub could not be reached from this browser. Check your connection, then open the release on GitHub.";
    }
    return error.message || "The latest release could not be loaded right now.";
  }

  function revealRelease(scope) {
    var loading = scope.querySelector("[data-release-loading]");
    var content = scope.querySelector("[data-release-content]");
    var error = scope.querySelector("[data-release-error]");
    if (loading) loading.hidden = true;
    if (content) content.hidden = false;
    if (error) error.hidden = true;
  }

  function showReleaseError(scope, message) {
    var loading = scope.querySelector("[data-release-loading]");
    var content = scope.querySelector("[data-release-content]");
    var error = scope.querySelector("[data-release-error]");
    if (loading) loading.hidden = true;
    if (content) content.hidden = true;
    if (error) {
      error.hidden = false;
      var messageNode = error.querySelector("[data-release-error-message]");
      if (messageNode) messageNode.textContent = message;
    }
  }

  function initReleasePanel() {
    var scope = document.querySelector("[data-release-root]");
    if (!scope) return;

    getLatestRelease()
      .then(function (release) {
        if (!release || !release.tag_name) throw new Error("The release response was incomplete.");

        var version = displayVersion(release);
        var apk = findAsset(release, "apk");
        if (!apk || !apk.browser_download_url) {
          throw new Error("This release does not include an APK asset.");
        }

        var shaAsset = findAsset(release, "sha256", apk);
        var checksum = digestFromRelease(release, apk);
        var browserUrl = release.html_url || RELEASES_URL;
        var releaseUrl = /^https:\/\/github\.com\//.test(browserUrl) ? browserUrl : RELEASES_URL;

        revealRelease(scope);

        setText(scope, "[data-release-version]", version);
        setText(scope, "[data-release-tag]", release.tag_name || "");
        setText(scope, "[data-release-date]", formatDate(release.published_at));
        setText(scope, "[data-release-size]", formatBytes(apk.size));
        setText(scope, "[data-release-name]", apk.name || "SRIFYY APK");
        setText(scope, "[data-release-notes-version]", version);
        scope.querySelectorAll("[data-release-filename]").forEach(function (node) {
          node.textContent = apk.name || "SRIFYY APK";
        });

        var downloadLinks = scope.querySelectorAll("[data-release-download]");
        downloadLinks.forEach(function (link) {
          link.href = apk.browser_download_url;
          var label = link.querySelector("[data-download-text]");
          if (label) label.textContent = "Download " + version;
        });

        var releaseLinks = scope.querySelectorAll("[data-release-page]");
        releaseLinks.forEach(function (link) {
          link.href = releaseUrl;
        });

        var shaLink = scope.querySelector("[data-sha-link]");
        if (shaLink && shaAsset) {
          shaLink.href = shaAsset.browser_download_url;
          shaLink.hidden = false;
        }

        var notes = scope.querySelector("[data-release-notes]");
        if (notes) renderReleaseNotes(notes, release.body);

        var status = scope.querySelector("[data-release-status]");
        if (status) status.textContent = "Published";

        var checksumNode = scope.querySelector("[data-release-checksum]");
        var copyButton = scope.querySelector("[data-copy-checksum]");

        function applyChecksum(value) {
          if (!checksumNode) return;
          if (value) {
            checksumNode.textContent = value;
            if (copyButton) {
              copyButton.hidden = false;
              copyButton.disabled = false;
              copyButton.dataset.checksum = value;
            }
          } else {
            checksumNode.textContent =
              "SHA-256 is not exposed by this API response. Use the .sha256 file beside the APK.";
            if (copyButton) copyButton.hidden = true;
          }
        }

        if (checksum) {
          applyChecksum(checksum);
        } else if (shaAsset) {
          readChecksumSidecar(shaAsset).then(function (value) {
            applyChecksum(value);
          });
        } else {
          applyChecksum("");
        }
      })
      .catch(function (error) {
        var message = describeReleaseError(error);
        showReleaseError(scope, message);
      });
  }

  function initLatestBadges() {
    var nodes = document.querySelectorAll("[data-latest-version]");
    if (!nodes.length) return;

    getLatestRelease()
      .then(function (release) {
        var version = displayVersion(release);
        nodes.forEach(function (node) {
          node.textContent = version;
        });

        document.querySelectorAll("[data-latest-date]").forEach(function (node) {
          node.textContent = formatDate(release.published_at);
        });
      })
      .catch(function () {
        nodes.forEach(function (node) {
          node.textContent = "latest release";
        });
      });
  }

  /* ---------- Copy checksum --------------------------------------------- */
  function copyText(text) {
    if (navigator.clipboard && window.isSecureContext) {
      return navigator.clipboard.writeText(text);
    }

    return new Promise(function (resolve, reject) {
      var area = document.createElement("textarea");
      area.value = text;
      area.setAttribute("readonly", "");
      area.style.position = "fixed";
      area.style.opacity = "0";
      document.body.appendChild(area);
      area.select();

      try {
        var ok = document.execCommand("copy");
        area.remove();
        ok ? resolve() : reject(new Error("Copy failed"));
      } catch (error) {
        area.remove();
        reject(error);
      }
    });
  }

  function initCopyButtons() {
    document.querySelectorAll("[data-copy-checksum]").forEach(function (button) {
      button.addEventListener("click", function () {
        var value = button.dataset.checksum || "";
        if (!value) return;

        copyText(value)
          .then(function () {
            button.classList.add("is-copied");
            var label = button.querySelector(".visually-hidden");
            if (label) label.textContent = "SHA-256 copied";
            window.setTimeout(function () {
              button.classList.remove("is-copied");
              if (label) label.textContent = "Copy SHA-256";
            }, 2000);
          })
          .catch(function () {
            var label = button.querySelector(".visually-hidden");
            if (label) label.textContent = "Copy failed";
          });
      });
    });
  }

  /* ---------- Legal table of contents ----------------------------------- */
  function initLegalToc() {
    var toc = document.querySelector("[data-legal-toc]");
    var article = document.querySelector("[data-legal-body]");
    if (!toc || !article) return;

    var links = Array.prototype.slice.call(toc.querySelectorAll('a[href^="#"]'));
    var headings = links
      .map(function (link) {
        var id = link.getAttribute("href").slice(1);
        return document.getElementById(id);
      })
      .filter(Boolean);

    if (!headings.length) return;

    function setActive(id) {
      links.forEach(function (link) {
        var active = link.getAttribute("href") === "#" + id;
        link.classList.toggle("is-active", active);
        if (active) {
          link.setAttribute("aria-current", "location");
        } else {
          link.removeAttribute("aria-current");
        }
      });
    }

    if (!("IntersectionObserver" in window)) return;

    var observer = new IntersectionObserver(
      function (entries) {
        var visible = entries
          .filter(function (entry) {
            return entry.isIntersecting;
          })
          .sort(function (a, b) {
            return a.boundingClientRect.top - b.boundingClientRect.top;
          });

        if (visible.length) setActive(visible[0].target.id);
      },
      { rootMargin: "-18% 0px -66% 0px", threshold: 0 }
    );

    headings.forEach(function (heading) {
      observer.observe(heading);
    });
  }

  /* ---------- Misc ------------------------------------------------------- */
  function initMisc() {
    document.querySelectorAll("[data-year]").forEach(function (node) {
      node.textContent = String(new Date().getFullYear());
    });

    document.querySelectorAll("[data-download-label]").forEach(function (link) {
      if (link.textContent.trim() === "") {
        link.textContent = "Download APK";
      }
    });
  }

  function init() {
    initHeader();
    initMobileNav();
    initReveal();
    initVisualizers();
    initReleasePanel();
    initLatestBadges();
    initCopyButtons();
    initLegalToc();
    initMisc();
  }

  if (document.readyState === "loading") {
    document.addEventListener("DOMContentLoaded", init);
  } else {
    init();
  }
})();
