package com.vibechrome.app.extensions

object ChromeBridgeJs {

    fun build(extId: String): String = JS.replace("__EXT_ID__", extId)

    private val JS = """
(function() {
    var EXT_ID = '__EXT_ID__';
    window.__vibeBridges = window.__vibeBridges || {};
    if (window.__vibeBridges[EXT_ID]) return;
    var CONTEXT_ID = 'ctx_' + Math.random().toString(36).slice(2);
    var bridge = window.VibeChromeBridge;

    function parse(json, fallback) {
        try { return JSON.parse(json); } catch (e) { return fallback; }
    }

    var onMessageListeners = [];

    function makeStorage(style) {
        function safe(fn, fallback) {
            try { return fn(); } catch (e) {
                try { console.warn('VibeChrome storage[' + EXT_ID + ']', e); } catch (_) {}
                return fallback;
            }
        }
        return {
            get: function(keys, cb) {
                var obj = safe(function() {
                    var raw = bridge.storageGet(EXT_ID, keys === undefined ? 'null' : JSON.stringify(keys));
                    return parse(raw, {});
                }, {});
                if (style === 'browser') return Promise.resolve(obj);
                if (typeof cb === 'function') cb(obj);
            },
            set: function(items, cb) {
                safe(function() { bridge.storageSet(EXT_ID, JSON.stringify(items || {})); }, null);
                if (style === 'browser') return Promise.resolve();
                if (typeof cb === 'function') cb();
            },
            remove: function(keys, cb) {
                safe(function() { bridge.storageRemove(EXT_ID, JSON.stringify(keys || [])); }, null);
                if (style === 'browser') return Promise.resolve();
                if (typeof cb === 'function') cb();
            },
            clear: function(cb) {
                safe(function() { bridge.storageClear(EXT_ID); }, null);
                if (style === 'browser') return Promise.resolve();
                if (typeof cb === 'function') cb();
            }
        };
    }

    function makeRuntime(style) {
        return {
            getURL: function(path) { return bridge.runtimeGetURL(EXT_ID, path || ''); },
            getManifest: function() { return parse(bridge.runtimeGetManifest(EXT_ID), {}); },
            id: EXT_ID,
            get lastError() { return null; },
            sendMessage: function(msg, cb) {
                bridge.runtimeSendMessage(EXT_ID, JSON.stringify({ contextId: CONTEXT_ID, payload: msg }));
                var response = null;
                if (style === 'browser') return Promise.resolve(response);
                if (typeof cb === 'function') cb(response);
            },
            onMessage: {
                addListener: function(fn) { onMessageListeners.push(fn); },
                removeListener: function(fn) {
                    var i = onMessageListeners.indexOf(fn);
                    if (i >= 0) onMessageListeners.splice(i, 1);
                }
            },
            onInstalled: { addListener: function() {}, removeListener: function() {} }
        };
    }

    function makeTabs(style) {
        function wrap(fn) {
            return function() {
                var args = Array.prototype.slice.call(arguments);
                var cb = null;
                if (typeof args[args.length - 1] === 'function') cb = args.pop();
                var result = fn(args);
                if (style === 'browser') return Promise.resolve(result);
                if (typeof cb === 'function') cb(result);
            };
        }
        return {
            query: wrap(function(args) {
                var info = args[0] || {};
                var all = parse(bridge.tabsQuery(), []);
                return all.filter(function(t) {
                    if (info.active && !t.active) return false;
                    if (info.currentWindow && !t.active) return false;
                    return true;
                });
            }),
            create: wrap(function(args) {
                var props = args[0] || {};
                var raw = bridge.tabsCreate(JSON.stringify(props));
                return parse(raw, null);
            }),
            sendMessage: wrap(function(args) {
                var tabId = args[0];
                var msg = args[1];
                bridge.tabsSendMessage(EXT_ID, String(tabId),
                    JSON.stringify({ contextId: CONTEXT_ID, payload: msg }));
                return null;
            }),
            executeScript: wrap(function(args) {
                var details = args[1] || {};
                var file = details.file;
                if (file) bridge.tabsExecuteScript(EXT_ID, String(args[0]), file);
                return [];
            }),
            get: wrap(function(args) {
                var all = parse(bridge.tabsQuery(), []);
                return all.filter(function(t) { return String(t.id) === String(args[0]); })[0] || null;
            })
        };
    }

    function makeScripting(style) {
        return {
            executeScript: function(options) {
                var files = (options && options.files) || [];
                var target = (options && options.target) || {};
                files.forEach(function(f) {
                    bridge.tabsExecuteScript(EXT_ID, String(target.tabId), f);
                });
                if (style === 'browser') return Promise.resolve([]);
                return { then: function() { return this; } };
            }
        };
    }

    function makeWebRequest(style) {
        return {
            onBeforeRequest: {
                addListener: function(fn, filter) {
                    try { bridge.addWebRequestFilter(EXT_ID, JSON.stringify(filter || {})); } catch (e) {}
                },
                removeListener: function() {}
            },
            onComplete: { addListener: function() {}, removeListener: function() {} }
        };
    }

    function makeDnr(style) {
        return {
            updateDynamicRules: function(options, cb) {
                bridge.updateDynamicRules(EXT_ID, JSON.stringify(options || {}));
                if (style === 'browser') return Promise.resolve();
                if (typeof cb === 'function') cb();
            },
            getDynamicRules: function(cb) {
                var rules = parse(bridge.getDynamicRules(EXT_ID), []);
                if (style === 'browser') return Promise.resolve({ rules: rules });
                if (typeof cb === 'function') cb({ rules: rules });
            }
        };
    }

    function makeAction() {
        return {
            onClicked: { addListener: function() {}, removeListener: function() {} },
            setBadgeText: function() {},
            setTitle: function() {}
        };
    }

    var messageBus = {
        onMessage: {
            addListener: function(fn) { onMessageListeners.push(fn); },
            removeListener: function(fn) {
                var i = onMessageListeners.indexOf(fn);
                if (i >= 0) onMessageListeners.splice(i, 1);
            }
        }
    };

    function pollMessages() {
        var messages = parse(bridge.takeMessages(EXT_ID), []);
        messages.forEach(function(envelope) {
            if (envelope.sentFrom === CONTEXT_ID) return;
            var sender = { id: EXT_ID, tab: null };
            onMessageListeners.forEach(function(fn) {
                try { fn(envelope.message, sender, function() {}); } catch (e) {}
            });
        });
    }
    setInterval(pollMessages, 400);

    var chromeApi = {
        storage: { local: makeStorage('chrome'), sync: makeStorage('chrome') },
        runtime: makeRuntime('chrome'),
        tabs: makeTabs('chrome'),
        scripting: makeScripting('chrome'),
        webRequest: makeWebRequest('chrome'),
        declarativeNetRequest: makeDnr('chrome'),
        action: makeAction(),
        browserAction: makeAction(),
        i18n: { getMessage: function(key) { return key; } }
    };

    var browserApi = {
        storage: { local: makeStorage('browser'), sync: makeStorage('browser') },
        runtime: (function() {
            var r = makeRuntime('browser');
            r.onMessage = messageBus.onMessage;
            return r;
        })(),
        tabs: makeTabs('browser'),
        scripting: makeScripting('browser'),
        webRequest: makeWebRequest('browser'),
        declarativeNetRequest: makeDnr('browser'),
        browserAction: makeAction(),
        pageAction: makeAction(),
        i18n: { getMessage: function(key) { return key; } }
    };

    window.__vibeBridges[EXT_ID] = { chrome: chromeApi, browser: browserApi };
    if (!window.__vibeExtensionApiLoaded) {
        window.__vibeExtensionApiLoaded = true;
        window.chrome = chromeApi;
        window.browser = browserApi;
    }

    window.__vibeDispatchMessage = function(extId, msgJson) {
        if (extId !== EXT_ID) return;
        var sender = { id: extId, tab: null };
        onMessageListeners.forEach(function(fn) {
            try { fn(parse(msgJson, {}), sender, function() {}); } catch (e) {}
        });
    };
})();
"""
}
