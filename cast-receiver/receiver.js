(function () {
  "use strict";

  var NAMESPACE = "urn:x-cast:com.scoredeck.scoreboard";
  var PROTOCOL_VERSION = 1;
  var BUILD_ID = "scoredeck-receiver-1";
  var INSTANCE_ID = "rx-" + Math.random().toString(36).slice(2, 10);

  var lastGameSessionId = null;
  var lastRevision = 0;
  var msgSeq = 0;

  var appEl = document.getElementById("app");
  var waitingView = document.getElementById("waitingView");
  var waitingTitleEl = document.getElementById("waitingTitle");
  var waitingTextEl = document.getElementById("waitingText");
  var scoreboardView = document.getElementById("scoreboardView");
  var gameTitleEl = document.getElementById("gameTitle");
  var groupNameEl = document.getElementById("groupName");
  var roundPillEl = document.getElementById("roundPill");
  var targetPillEl = document.getElementById("targetPill");
  var playersGridEl = document.getElementById("playersGrid");
  var brandTextEl = document.getElementById("brandText");

  function nextMessageId() {
    msgSeq += 1;
    return INSTANCE_ID + ":" + msgSeq;
  }

  function applyTheme(theme) {
    if (!theme || !theme.roles) return;
    var r = theme.roles;
    var root = document.documentElement.style;
    if (r.background) root.setProperty("--bg", r.background);
    if (r.surface) root.setProperty("--surface", r.surface);
    if (r.surfaceLeader) root.setProperty("--surface-leader", r.surfaceLeader);
    if (r.border) root.setProperty("--border", r.border);
    if (r.text) root.setProperty("--text", r.text);
    if (r.muted) root.setProperty("--muted", r.muted);
    if (r.accent) root.setProperty("--accent", r.accent);
    if (r.positive) root.setProperty("--positive", r.positive);
    if (r.negative) root.setProperty("--negative", r.negative);
    if (r.gold) root.setProperty("--gold", r.gold);
  }

  function applyPresentation(pres) {
    if (!pres) return;
    if (pres.languageTag) {
      document.documentElement.lang = pres.languageTag;
    }
    document.documentElement.dir = pres.layoutDirection === "RTL" ? "rtl" : "ltr";
    if (pres.brandText) {
      brandTextEl.textContent = pres.brandText;
    }
    if (pres.waitingTitle) {
      waitingTitleEl.textContent = pres.waitingTitle;
    }
    if (pres.waitingText) {
      waitingTextEl.textContent = pres.waitingText;
    }
  }

  function initials(name) {
    var parts = String(name || "?").trim().split(/\s+/).filter(Boolean);
    if (parts.length === 0) return "?";
    if (parts.length === 1) return parts[0].slice(0, 2).toUpperCase();
    return (parts[0][0] + parts[parts.length - 1][0]).toUpperCase();
  }

  function columnsForCount(count) {
    if (count >= 13) return 4;
    if (count >= 7) return 3;
    if (count >= 5) return 2;
    return 1;
  }

  function renderPlayers(players, leaderLabel) {
    var cols = columnsForCount(players.length);
    var rows = Math.max(1, Math.ceil(players.length / cols));
    playersGridEl.style.setProperty("--cols", String(cols));
    playersGridEl.style.setProperty("--rows", String(rows));
    playersGridEl.classList.toggle("players-grid--compact", rows >= 4 && rows < 5);
    playersGridEl.classList.toggle("players-grid--dense", rows >= 5);
    playersGridEl.innerHTML = "";

    players.forEach(function (p) {
      var card = document.createElement("article");
      card.className = "player-card" + (p.isLeader ? " player-card--leader" : "");
      card.setAttribute("role", "listitem");

      var rank = document.createElement("div");
      rank.className = "player-card__rank";
      rank.textContent = "#" + p.rank;

      var avatar = document.createElement("div");
      avatar.className = "player-card__avatar";
      avatar.style.background = p.avatarColorHex || "#334155";
      avatar.textContent = initials(p.name);

      var info = document.createElement("div");
      info.className = "player-card__info";

      var nameRow = document.createElement("div");
      nameRow.className = "player-card__name-row";

      var nameEl = document.createElement("div");
      nameEl.className = "player-card__name";
      nameEl.textContent = p.name;
      nameRow.appendChild(nameEl);

      if (p.isLeader && leaderLabel) {
        var tag = document.createElement("span");
        tag.className = "player-card__leader-tag";
        tag.textContent = "★ " + leaderLabel;
        nameRow.appendChild(tag);
      }

      info.appendChild(nameRow);

      if (typeof p.progressFraction === "number" && isFinite(p.progressFraction)) {
        var bar = document.createElement("div");
        bar.className = "player-card__progress";
        var fill = document.createElement("div");
        fill.className = "player-card__progress-fill";
        var pct = Math.max(0, Math.min(100, Math.round(p.progressFraction * 100)));
        fill.style.width = pct + "%";
        bar.appendChild(fill);
        info.appendChild(bar);
      }

      var scores = document.createElement("div");
      scores.className = "player-card__scores";

      if (p.roundDeltaText) {
        var delta = document.createElement("div");
        var cls = "player-card__delta ";
        if (typeof p.roundDelta === "number" && p.roundDelta > 0) {
          cls += "player-card__delta--pos";
        } else if (typeof p.roundDelta === "number" && p.roundDelta < 0) {
          cls += "player-card__delta--neg";
        } else {
          cls += "player-card__delta--zero";
        }
        delta.className = cls;
        delta.textContent = p.roundDeltaText;
        scores.appendChild(delta);
      }

      var total = document.createElement("div");
      total.className = "player-card__total";
      total.textContent = p.scoreText != null ? p.scoreText : String(p.score);
      scores.appendChild(total);

      card.appendChild(rank);
      card.appendChild(avatar);
      card.appendChild(info);
      card.appendChild(scores);
      playersGridEl.appendChild(card);
    });
  }

  function renderSnapshot(payload) {
    applyTheme(payload.theme);
    applyPresentation(payload.presentation);

    if (payload.mode !== "scoreboard" || !payload.game) {
      appEl.classList.add("app--waiting");
      waitingView.hidden = false;
      scoreboardView.hidden = true;
      return;
    }

    appEl.classList.remove("app--waiting");
    waitingView.hidden = true;
    scoreboardView.hidden = false;

    var game = payload.game;
    var pres = payload.presentation || {};

    gameTitleEl.textContent = game.gameTitle || pres.brandText || "ScoreDeck";
    groupNameEl.textContent = game.groupName || "";

    if (pres.roundLabel) {
      roundPillEl.textContent = pres.roundLabel;
      roundPillEl.hidden = false;
    } else {
      roundPillEl.hidden = true;
    }

    if (pres.targetLabel) {
      targetPillEl.textContent = pres.targetLabel;
      targetPillEl.hidden = false;
    } else {
      targetPillEl.hidden = true;
    }

    renderPlayers(Array.isArray(payload.players) ? payload.players : [], pres.leaderLabel || "");
  }

  function handleMessage(rawData, senderId, sendReply) {
    var msg = rawData;
    if (typeof rawData === "string") {
      try {
        msg = JSON.parse(rawData);
      } catch (e) {
        sendReply(senderId, {
          protocolVersion: PROTOCOL_VERSION,
          messageType: "diagnostic",
          messageId: nextMessageId(),
          severity: "ERROR",
          code: "INVALID_JSON",
          details: String(e)
        });
        return;
      }
    }

    if (!msg || msg.messageType !== "snapshot" || !msg.payload) {
      sendReply(senderId, {
        protocolVersion: PROTOCOL_VERSION,
        messageType: "diagnostic",
        messageId: nextMessageId(),
        severity: "WARNING",
        code: "UNSUPPORTED_MESSAGE",
        relatedMessageId: msg && msg.messageId ? String(msg.messageId) : null,
        details: "Expected snapshot message"
      });
      return;
    }

    if (msg.gameSessionId === lastGameSessionId && typeof msg.revision === "number" && msg.revision < lastRevision) {
      return;
    }

    lastGameSessionId = msg.gameSessionId || null;
    lastRevision = typeof msg.revision === "number" ? msg.revision : lastRevision + 1;
    renderSnapshot(msg.payload);
  }

  function startCastReceiver() {
    var context = cast.framework.CastReceiverContext.getInstance();

    function sendToSender(senderId, obj) {
      try {
        context.sendCustomMessage(NAMESPACE, senderId, obj);
      } catch (e) {
        console.warn("ScoreDeckCast: sendCustomMessage failed", e);
      }
    }

    context.addCustomMessageListener(NAMESPACE, function (event) {
      handleMessage(event.data, event.senderId, sendToSender);
    });

    context.addEventListener(cast.framework.system.EventType.SENDER_CONNECTED, function (event) {
      var sid = event.senderId;
      sendToSender(sid, {
        protocolVersion: PROTOCOL_VERSION,
        messageType: "ready",
        messageId: nextMessageId(),
        receiverInstanceId: INSTANCE_ID,
        receiverBuildId: BUILD_ID,
        supportedProtocol: { min: 1, max: PROTOCOL_VERSION },
        capabilities: ["scoreboard-v1", "theme-roles"]
      });
      sendToSender(sid, {
        protocolVersion: PROTOCOL_VERSION,
        messageType: "snapshot-request",
        messageId: nextMessageId(),
        receiverInstanceId: INSTANCE_ID,
        reason: lastGameSessionId ? "RECONNECT" : "INITIAL",
        lastAppliedGameSessionId: lastGameSessionId,
        lastAppliedRevision: lastRevision || null
      });
    });

    var options = new cast.framework.CastReceiverOptions();
    options.disableIdleTimeout = true;
    options.customNamespaces = {};
    options.customNamespaces[NAMESPACE] = cast.framework.system.MessageType.JSON;
    context.start(options);
  }

  function startDemoPreview() {
    renderSnapshot({
      mode: "scoreboard",
      game: {
        gameTitle: "Flip 7",
        groupName: "Friday Night",
        roundNumber: 4,
        targetScore: 200
      },
      presentation: {
        languageTag: "en",
        layoutDirection: "LTR",
        brandText: "ScoreDeck",
        roundLabel: "Round 4",
        targetLabel: "Target 200",
        leaderLabel: "Leading",
        waitingTitle: "Flip 7",
        waitingText: "Waiting for game…"
      },
      players: [
        { id: "1", rank: 1, name: "Alex", avatarColorHex: "#0EA5E9", score: 164, scoreText: "164", roundDelta: 42, roundDeltaText: "+42", isLeader: true, progressFraction: 0.82 },
        { id: "2", rank: 2, name: "Sam", avatarColorHex: "#10B981", score: 138, scoreText: "138", roundDelta: 27, roundDeltaText: "+27", isLeader: false, progressFraction: 0.69 },
        { id: "3", rank: 3, name: "Maya", avatarColorHex: "#F59E0B", score: 112, scoreText: "112", roundDelta: 0, roundDeltaText: "0", isLeader: false, progressFraction: 0.56 },
        { id: "4", rank: 4, name: "Liam", avatarColorHex: "#EC4899", score: 89, scoreText: "89", roundDelta: -15, roundDeltaText: "-15", isLeader: false, progressFraction: 0.445 }
      ]
    });
  }

  if (typeof cast !== "undefined" && cast.framework && cast.framework.CastReceiverContext) {
    startCastReceiver();
  } else if (window.location.search.indexOf("demo=1") >= 0) {
    startDemoPreview();
  }
})();
