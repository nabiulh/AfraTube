package com.afratube.app

object UserScripts {

    /**
     * Core native-app polish: removes mobile "Open in App" banners,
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
                'ytm-promo-renderer, ytm-upsell-dialog-renderer, .upsell-dialog-lightbox, .mobile-topbar-header-endpoint[href*="play.google"], ytm-app-promo-renderer, .open-in-app-banner, ytm-statement-banner-renderer { display: none !important; }',
                'tp-yt-paper-dialog ytm-mealbar-promo-renderer { display: none !important; }'
            ].join('\n');
            (document.head || document.documentElement).appendChild(style);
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
            adStyle.textContent = [
                'ytm-promoted-sparkles-web-renderer, ytm-promoted-video-renderer, ytm-companion-ad-renderer, ytm-ad-slot-renderer, ad-slot-renderer, .ad-created-by-yt, .ytp-ad-overlay-container, .ytp-ad-message-container { display: none !important; }'
            ].join('\n');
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
     * Optional toggle: hide Shorts shelves and Shorts pivot tab.
     */
    const val HIDE_SHORTS_JS: String = """
        (function() {
            if (window.__afraShortsHidden) return;
            window.__afraShortsHidden = true;
            var style = document.createElement('style');
            style.id = 'afratube-shorts-style';
            style.textContent = [
                'ytm-reel-shelf-renderer, ytm-rich-section-renderer:has(ytm-reel-shelf-renderer), ytm-pivot-bar-item-renderer:has(.pivot-shorts), ytd-reel-shelf-renderer { display: none !important; }'
            ].join('\n');
            (document.head || document.documentElement).appendChild(style);
        })();
    """

    /**
     * Wrap user-provided JavaScript safely.
     */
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
