package com.pricedrop.app.picker

import org.json.JSONArray
import org.json.JSONObject

object SelectorScript {

  fun buildPickerScript(enabled: Boolean): String {
    val activeFlag = if (enabled) "true" else "false"
    return """
      (function() {
        window.__priceDropPickerActive = $activeFlag;
        if (window.__priceDropInstalled) {
          if (!window.__priceDropPickerActive && window.__priceDropOverlay) {
            window.__priceDropOverlay.style.display = 'none';
          }
          return;
        }
        window.__priceDropInstalled = true;

        var overlay = document.createElement('div');
        overlay.style.position = 'fixed';
        overlay.style.pointerEvents = 'none';
        overlay.style.zIndex = '2147483647';
        overlay.style.border = '3px solid #10B981';
        overlay.style.background = 'rgba(16, 185, 129, 0.16)';
        overlay.style.borderRadius = '6px';
        overlay.style.display = 'none';
        document.documentElement.appendChild(overlay);
        window.__priceDropOverlay = overlay;

        function cssEscape(str) {
          if (window.CSS && CSS.escape) return CSS.escape(str);
          return String(str).replace(/([^\w-])/g, '\\$1');
        }

        function isUnique(sel) {
          try {
            return document.querySelectorAll(sel).length === 1;
          } catch (e) {
            return false;
          }
        }

        function buildCssPath(el) {
          var parts = [];
          var cur = el;
          var depth = 0;
          while (cur && cur.nodeType === 1 && depth < 6) {
            if (cur.id && !/^\d/.test(cur.id) && cur.id.length < 48) {
              var idSel = '#' + cssEscape(cur.id);
              parts.unshift(idSel);
              var joined = parts.join(' > ');
              if (isUnique(joined)) return joined;
            }
            var tag = cur.tagName.toLowerCase();
            if (tag === 'html' || tag === 'body') break;
            var seg = tag;
            var testId = cur.getAttribute('data-testid') || cur.getAttribute('itemprop');
            if (testId) {
              var attrName = cur.getAttribute('data-testid') ? 'data-testid' : 'itemprop';
              seg += '[' + attrName + '="' + testId.replace(/"/g, '\\"') + '"]';
            } else if (cur.className && typeof cur.className === 'string') {
              var classes = cur.className.trim().split(/\s+/)
                .filter(function(c) { return c && c.length < 32 && !/\d{4,}/.test(c); })
                .slice(0, 2);
              if (classes.length > 0) {
                seg += '.' + classes.map(cssEscape).join('.');
              }
            }
            if (cur.parentElement) {
              var siblings = Array.prototype.filter.call(cur.parentElement.children, function(s) {
                return s.tagName === cur.tagName;
              });
              if (siblings.length > 1) {
                var idx = siblings.indexOf(cur) + 1;
                seg += ':nth-of-type(' + idx + ')';
              }
            }
            parts.unshift(seg);
            var candidate = parts.join(' > ');
            if (isUnique(candidate)) return candidate;
            cur = cur.parentElement;
            depth++;
          }
          return parts.join(' > ');
        }

        function buildFallbacks(el, primary) {
          var list = [];
          var attrs = ['itemprop', 'data-testid', 'data-price', 'data-qa'];
          for (var i = 0; i < attrs.length; i++) {
            var v = el.getAttribute(attrs[i]);
            if (v) {
              var s = el.tagName.toLowerCase() + '[' + attrs[i] + '="' + v.replace(/"/g, '\\"') + '"]';
              if (s !== primary) list.push(s);
            }
          }
          var nthChain = [];
          var cur = el;
          for (var d = 0; d < 5 && cur && cur.parentElement; d++) {
            var tag = cur.tagName.toLowerCase();
            if (tag === 'body' || tag === 'html') break;
            var sibs = Array.prototype.filter.call(cur.parentElement.children, function(c) {
              return c.tagName === cur.tagName;
            });
            var idx = sibs.indexOf(cur) + 1;
            nthChain.unshift(tag + ':nth-of-type(' + idx + ')');
            cur = cur.parentElement;
          }
          if (nthChain.length > 0) {
            var nthSel = nthChain.join(' > ');
            if (nthSel !== primary) list.push(nthSel);
          }
          return list.slice(0, 3);
        }

        function cleanText(el) {
          var marked = [];
          try {
            var liveNodes = el.querySelectorAll('*');
            for (var k = 0; k < liveNodes.length; k++) {
              var dec = window.getComputedStyle(liveNodes[k]).textDecorationLine || '';
              if (dec.indexOf('line-through') !== -1) {
                liveNodes[k].setAttribute('data-pd-strike', '1');
                marked.push(liveNodes[k]);
              }
            }
          } catch (e) {}
          var clone = el.cloneNode(true);
          for (var m = 0; m < marked.length; m++) marked[m].removeAttribute('data-pd-strike');
          var strikes = clone.querySelectorAll('del, s, strike, [style*="line-through"], [data-pd-strike], .yRaY8j, ._3I9_wc, .a-text-price');
          for (var i = 0; i < strikes.length; i++) {
            strikes[i].remove();
          }
          var txt = (clone.innerText || clone.textContent || '').replace(/(\d),\s+(\d)/g, '$1,$2').trim();
          return txt || (el.innerText || el.textContent || '').replace(/(\d),\s+(\d)/g, '$1,$2').trim();
        }

        function pickBestTarget(rawTarget) {
          var cur = rawTarget;
          for (var i = 0; i < 4 && cur && cur !== document.body; i++) {
            var txt = cleanText(cur);
            if (/\d/.test(txt) && txt.length <= 60) {
              return cur;
            }
            cur = cur.parentElement;
          }
          return rawTarget;
        }

        function highlight(el) {
          if (!el || !el.getBoundingClientRect) return;
          var r = el.getBoundingClientRect();
          overlay.style.left = r.left + 'px';
          overlay.style.top = r.top + 'px';
          overlay.style.width = r.width + 'px';
          overlay.style.height = r.height + 'px';
          overlay.style.display = 'block';
        }

        document.addEventListener('click', function(e) {
          if (!window.__priceDropPickerActive) return;
          e.preventDefault();
          e.stopPropagation();

          var target = pickBestTarget(e.target);
          highlight(target);

          var primary = buildCssPath(target);
          var fallbacks = buildFallbacks(target, primary);
          var priceText = cleanText(target);
          var ogTitle = document.querySelector('meta[property="og:title"]');
          var h1 = document.querySelector('h1');
          var title = (h1 && h1.innerText ? h1.innerText.trim() : '') ||
            (ogTitle && ogTitle.content ? ogTitle.content.trim() : '') ||
            document.title || '';
          var ogImg = document.querySelector('meta[property="og:image"]');
          var imageUrl = ogImg && ogImg.content ? ogImg.content : '';
          var anchor = target.parentElement ? (target.parentElement.innerText || '').trim().slice(0, 120) : '';

          var payload = JSON.stringify({
            priceText: priceText,
            primarySelector: primary,
            fallbackSelectors: fallbacks,
            anchorText: anchor,
            title: title,
            imageUrl: imageUrl,
            url: window.location.href
          });
          if (window.PriceDropBridge && window.PriceDropBridge.onElementPicked) {
            window.PriceDropBridge.onElementPicked(payload);
          }
        }, true);
      })();
    """.trimIndent()
  }

  fun buildExtractScript(selectors: List<String>, anchorText: String): String {
    val selArray = JSONArray(selectors).toString()
    val anchorJson = JSONObject.quote(anchorText)
    return """
      (function() {
        var selectors = $selArray;
        var anchorText = $anchorJson;

        function cleanText(el) {
          var marked = [];
          try {
            var liveNodes = el.querySelectorAll('*');
            for (var k = 0; k < liveNodes.length; k++) {
              var dec = window.getComputedStyle(liveNodes[k]).textDecorationLine || '';
              if (dec.indexOf('line-through') !== -1) {
                liveNodes[k].setAttribute('data-pd-strike', '1');
                marked.push(liveNodes[k]);
              }
            }
          } catch (e) {}
          var clone = el.cloneNode(true);
          for (var m = 0; m < marked.length; m++) marked[m].removeAttribute('data-pd-strike');
          var strikes = clone.querySelectorAll('del, s, strike, [style*="line-through"], [data-pd-strike], .yRaY8j, ._3I9_wc, .a-text-price');
          for (var i = 0; i < strikes.length; i++) {
            strikes[i].remove();
          }
          var txt = (clone.innerText || clone.textContent || '').replace(/(\d),\s+(\d)/g, '$1,$2').trim();
          return txt || (el.innerText || el.textContent || '').replace(/(\d),\s+(\d)/g, '$1,$2').trim();
        }

        function isOos(txt) {
          var l = (txt || '').toLowerCase();
          return l.indexOf('out of stock') !== -1 ||
            l.indexOf('currently unavailable') !== -1 ||
            l.indexOf('sold out') !== -1;
        }

        var matchedSelector = '';
        var priceText = '';
        var inStock = true;

        for (var i = 0; i < selectors.length; i++) {
          var s = selectors[i];
          if (!s) continue;
          try {
            var el = document.querySelector(s);
            if (el) {
              var txt = cleanText(el);
              if (/\d/.test(txt)) {
                priceText = txt;
                matchedSelector = s;
                var parentTxt = el.parentElement ? el.parentElement.innerText : '';
                inStock = !isOos(parentTxt + ' ' + txt);
                break;
              }
            }
          } catch (e) {}
        }

        if (!priceText) {
          var itemprop = document.querySelector('[itemprop="price"]');
          if (itemprop) {
            priceText = itemprop.getAttribute('content') || cleanText(itemprop);
            matchedSelector = '[itemprop="price"]';
          }
        }

        if (!priceText && anchorText) {
          var words = anchorText.split(/\s+/).filter(function(w) { return w.length >= 4 && !/^\d+$/.test(w); }).slice(0, 3);
          var candidates = document.querySelectorAll('[class*="price"], [id*="price"], [data-testid*="price"]');
          for (var j = 0; j < candidates.length; j++) {
            var c = candidates[j];
            var pTxt = c.parentElement ? (c.parentElement.innerText || '') : '';
            if (words.some(function(w) { return pTxt.toLowerCase().indexOf(w.toLowerCase()) !== -1; })) {
              var candidateTxt = cleanText(c);
              if (/\d/.test(candidateTxt)) {
                priceText = candidateTxt;
                break;
              }
            }
          }
        }

        var bodySample = (document.body ? document.body.innerText : '').slice(0, 2500);
        if (inStock && isOos(bodySample)) {
          inStock = false;
        }

        var ogImg = document.querySelector('meta[property="og:image"]');
        return JSON.stringify({
          priceText: priceText,
          inStock: inStock,
          matchedSelector: matchedSelector,
          imageUrl: ogImg && ogImg.content ? ogImg.content : '',
          pageUrl: window.location.href
        });
      })();
    """.trimIndent()
  }
}
