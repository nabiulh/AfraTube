package com.afratube.app

object UserScripts {

    /**
     * Core native-app polish: removes ALL mobile "Open App" buttons/banners,
     * prevents white flashes, disables browser tap highlight.
     */
    const val BASE_NATIVE_CSS_JS: String = """
        (function() {
            if (window.__afraBaseApplied) return;
            window.__afraBaseApplied = true;

            var style = document.createElement('style');
            style.id = 'afratube-base-style';
            style.textContent = [
                'html, body { background-color: #0F0F0F !important; -webkit-tap-highlight-color: transparent !important; overscroll-behavior-y: contain; }',
                'ytm-promo-renderer, ytm-upsell-dialog-renderer, .upsell-dialog-lightbox, ytm-app-promo-renderer, ytm-statement-banner-renderer, ytm-mealbar-promo-renderer, .open-in-app-banner, a[href*="play.google.com"], a[href*="intent://"], button[aria-label*="Open App"], button[aria-label*="Open YouTube"], tp-yt-paper-dialog ytm-mealbar-promo-renderer { display: none !important; visibility: hidden !important; height: 0 !important; pointer-events: none !important; }',
                '.afra-tr-inline { display: block !important; color: #FFD54F !important; font-size: 0.92em !important; line-height: 1.38 !important; margin-top: 3px !important; padding-left: 6px !important; border-left: 2px solid #FF1E2D !important; font-weight: 400 !important; white-space: pre-wrap !important; }',
                '.afra-sub-tr { display: block !important; color: #FFE082 !important; font-size: 0.96em !important; line-height: 1.28 !important; margin-top: 2px !important; text-shadow: 0 1px 3px rgba(0,0,0,0.95) !important; background: rgba(0,0,0,0.58) !important; padding: 2px 6px !important; border-radius: 4px !important; }'
            ].join('\n');
            (document.head || document.documentElement).appendChild(style);

            // Also neutralize YouTube mobile's "Open App" top header chip by text
            function hideOpenAppChips() {
                try {
                    var btns = document.querySelectorAll('a, button, ytm-button-renderer');
                    for (var i = 0; i < btns.length; i++) {
                        var el = btns[i];
                        var txt = (el.textContent || '').trim().toLowerCase();
                        if (txt === 'open app' || txt === 'get app' || txt === 'open youtube' || txt === 'use the app') {
                            el.style.setProperty('display', 'none', 'important');
                        }
                    }
                } catch (e) {}
            }
            hideOpenAppChips();
            setInterval(hideOpenAppChips, 1500);
        })();
    """

    /**
     * Prevents YouTube mobile web from detecting backgrounding via visibilityState
     * so audio/video playback keeps running when minimized or in PiP.
     */
    const val BACKGROUND_PLAY_JS: String = """
        (function() {
            if (window.__afraBgApplied) return;
            window.__afraBgApplied = true;
            try {
                Object.defineProperty(document, 'hidden', { get: function() { return false; }, configurable: true });
                Object.defineProperty(document, 'webkitHidden', { get: function() { return false; }, configurable: true });
                Object.defineProperty(document, 'visibilityState', { get: function() { return 'visible'; }, configurable: true });
                document.addEventListener('visibilitychange', function(e) {
                    e.stopImmediatePropagation();
                }, true);
            } catch (e) {}
        })();
    """

    /**
     * Hides promoted ad cards and automatically clicks Skip / speeds through skippable ads.
     */
    const val AD_HELPER_JS: String = """
        (function() {
            if (window.__afraAdApplied) return;
            window.__afraAdApplied = true;

            var adStyle = document.createElement('style');
            adStyle.id = 'afratube-ad-style';
            adStyle.textContent = 'ytm-promoted-sparkles-web-renderer, ytm-promoted-video-renderer, ytm-companion-ad-renderer, ytm-ad-slot-renderer, ad-slot-renderer, .ad-created-by-yt, .ytp-ad-overlay-container, .ytp-ad-message-container { display: none !important; }';
            (document.head || document.documentElement).appendChild(adStyle);

            setInterval(function() {
                try {
                    var skipSelectors = [
                        '.ytp-ad-skip-button',
                        '.ytp-ad-skip-button-modern',
                        '.ytp-skip-ad-button',
                        'button.ytp-ad-skip-button-modern'
                    ];
                    for (var i = 0; i < skipSelectors.length; i++) {
                        var btn = document.querySelector(skipSelectors[i]);
                        if (btn && btn.offsetParent !== null) {
                            btn.click();
                            return;
                        }
                    }
                    var adPlaying = document.querySelector('.ad-showing, .ad-interrupting');
                    var video = document.querySelector('video');
                    if (adPlaying && video) {
                        video.muted = true;
                        if (isFinite(video.duration) && video.duration > 0) {
                            video.currentTime = video.duration;
                        }
                    }
                } catch (e) {}
            }, 600);
        })();
    """

    /**
     * Optional toggle: hide Shorts shelves and Shorts tab.
     */
    const val HIDE_SHORTS_JS: String = """
        (function() {
            if (window.__afraShortsHidden) return;
            window.__afraShortsHidden = true;
            var style = document.createElement('style');
            style.id = 'afratube-shorts-style';
            style.textContent = 'ytm-reel-shelf-renderer, ytm-rich-section-renderer:has(ytm-reel-shelf-renderer), ytm-pivot-bar-item-renderer:has(.pivot-shorts), ytd-reel-shelf-renderer { display: none !important; }';
            (document.head || document.documentElement).appendChild(style);
        })();
    """

    /**
     * Immersive Translate Core JS Engine:
     * - Receives results from Kotlin bridge `window.AfraBridge.translate(id, text, lang)`
     * - Translates YouTube video captions/subtitles in real time (bilingual!)
     * - Translates titles, descriptions, and comments inline when toggled
     */
    fun immersiveTranslateSetupJs(
        enableSubs: Boolean,
        enablePage: Boolean,
        bilingual: Boolean,
        targetLang: String
    ): String {
        return """
            (function() {
                window.__afraTrConfig = {
                    subs: $enableSubs,
                    page: $enablePage,
                    bilingual: $bilingual,
                    lang: '$targetLang'
                };

                if (!window.__afraTrCallbacks) {
                    window.__afraTrCallbacks = {};
                    window.__afraTrSeq = 1;
                    window.__afraSubLastText = '';
                    window.__afraSubCache = {};
                }

                window.__afraOnTranslated = function(id, translated) {
                    var cb = window.__afraTrCallbacks[id];
                    if (cb) {
                        delete window.__afraTrCallbacks[id];
                        cb(translated);
                    }
                };

                window.__afraRequestTranslate = function(text, cb) {
                    if (!window.AfraBridge || !text) return;
                    var t = text.trim();
                    if (!t) return;
                    var id = 'tr_' + (window.__afraTrSeq++);
                    window.__afraTrCallbacks[id] = cb;
                    try {
                        window.AfraBridge.translate(id, t, window.__afraTrConfig.lang);
                    } catch (e) {
                        delete window.__afraTrCallbacks[id];
                    }
                };

                // --- 1. Bilingual Video Subtitles (Immersive Translate Style) ---
                if (!window.__afraSubLoopStarted) {
                    window.__afraSubLoopStarted = true;
                    setInterval(function() {
                        if (!window.__afraTrConfig.subs) {
                            var oldBox = document.getElementById('afra-sub-overlay');
                            if (oldBox) oldBox.style.display = 'none';
                            return;
                        }
                        try {
                            var segs = document.querySelectorAll('.ytp-caption-segment, .captions-text span');
                            if (!segs || segs.length === 0) {
                                var emptyBox = document.getElementById('afra-sub-overlay');
                                if (emptyBox) emptyBox.style.display = 'none';
                                return;
                            }
                            var combined = '';
                            for (var i = 0; i < segs.length; i++) {
                                combined += (i > 0 ? ' ' : '') + (segs[i].textContent || '').trim();
                            }
                            combined = combined.replace(/\s+/g, ' ').trim();
                            if (!combined) return;

                            var capContainer = document.querySelector('.ytp-caption-window-container, .player-caption-container, #movie_player');
                            if (!capContainer) return;

                            var overlay = document.getElementById('afra-sub-overlay');
                            if (!overlay) {
                                overlay = document.createElement('div');
                                overlay.id = 'afra-sub-overlay';
                                overlay.className = 'afra-sub-tr';
                                overlay.style.cssText = 'position:absolute;left:6%;right:6%;bottom:18%;z-index:9999;text-align:center;pointer-events:none;font-size:15px;';
                                capContainer.appendChild(overlay);
                            }

                            var cacheKey = window.__afraTrConfig.lang + '::' + combined;
                            if (window.__afraSubCache[cacheKey]) {
                                overlay.textContent = window.__afraSubCache[cacheKey];
                                overlay.style.display = 'block';
                                return;
                            }

                            if (combined === window.__afraSubLastText) return;
                            window.__afraSubLastText = combined;

                            window.__afraRequestTranslate(combined, function(translated) {
                                if (!translated) return;
                                window.__afraSubCache[cacheKey] = translated;
                                if (window.__afraSubLastText === combined) {
                                    var box = document.getElementById('afra-sub-overlay');
                                    if (box) {
                                        box.textContent = translated;
                                        box.style.display = 'block';
                                    }
                                }
                            });
                        } catch (e) {}
                    }, 350);
                }

                // --- 2. Bilingual Page / Titles / Comments Translation ---
                window.__afraTranslatePageNow = function() {
                    var selectors = [
                        '.media-item-headline',
                        'ytm-video-with-context-renderer h3',
                        '.slim-video-information-title',
                        '.slim-video-metadata-title',
                        'ytm-comment-renderer .comment-text',
                        '.comment-content',
                        '#description-inner',
                        'yt-formatted-string#content-text',
                        'h1.ytd-watch-metadata'
                    ].join(',');

                    var nodes = document.querySelectorAll(selectors);
                    var count = 0;
                    for (var i = 0; i < nodes.length && count < 45; i++) {
                        var el = nodes[i];
                        if (el.getAttribute('data-afra-tr') === window.__afraTrConfig.lang) continue;
                        var text = (el.textContent || '').trim();
                        if (!text || text.length < 3 || text.length > 600) continue;
                        el.setAttribute('data-afra-tr', window.__afraTrConfig.lang);
                        count++;

                        (function(targetEl, origText) {
                            window.__afraRequestTranslate(origText, function(translated) {
                                if (!translated || translated === origText) return;
                                var existing = targetEl.parentNode && targetEl.parentNode.querySelector('.afra-tr-inline[data-for="' + window.__afraTrConfig.lang + '"]');
                                if (existing) {
                                    existing.textContent = translated;
                                    return;
                                }
                                if (window.__afraTrConfig.bilingual) {
                                    var span = document.createElement('span');
                                    span.className = 'afra-tr-inline';
                                    span.setAttribute('data-for', window.__afraTrConfig.lang);
                                    span.textContent = translated;
                                    targetEl.appendChild(span);
                                } else {
                                    targetEl.setAttribute('data-afra-orig', origText);
                                    targetEl.textContent = translated;
                                }
                            });
                        })(el, text);
                    }
                    return count;
                };

                window.__afraClearPageTranslations = function() {
                    var inlines = document.querySelectorAll('.afra-tr-inline');
                    for (var i = 0; i < inlines.length; i++) {
                        if (inlines[i].parentNode) inlines[i].parentNode.removeChild(inlines[i]);
                    }
                    var marked = document.querySelectorAll('[data-afra-tr]');
                    for (var j = 0; j < marked.length; j++) {
                        var orig = marked[j].getAttribute('data-afra-orig');
                        if (orig) marked[j].textContent = orig;
                        marked[j].removeAttribute('data-afra-tr');
                        marked[j].removeAttribute('data-afra-orig');
                    }
                };

                if (window.__afraTrConfig.page) {
                    window.__afraTranslatePageNow();
                }
            })();
        """.trimIndent()
    }

    fun wrapCustomScript(rawJs: String): String {
        if (rawJs.isBlank()) return ""
        return """
            (function() {
                try {
                    $rawJs
                } catch (err) {
                    console.log('AfraTube userscript error:', err);
                }
            })();
        """.trimIndent()
    }
}
