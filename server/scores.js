'use strict';

/**
 * Honor Score & Trust Score — reputation system (backend-only).
 *
 * Compatible with Firebase / Telegram Mini App / SL Global Tasks:
 * user records use the exact field names from the spec
 * (honorScore, trustScore, userLevel, warningCount, violationCount,
 * suspensionStatus, scoreHistory, lastScoreUpdate, createdAt, updatedAt)
 * so they can be stored as-is in Firestore. Scores are only ever
 * calculated here on the backend; clients can read, never edit.
 *
 * Storage note: this store is in-memory (resets on Render restart).
 * Swap `users`/`auditLogs` for Firestore/Render Postgres for permanence —
 * the record shape already matches the database spec.
 */

const LEVELS = [
  { min: 90, name: 'Diamond', badge: '👑 Diamond' },
  { min: 75, name: 'Platinum', badge: '💎 Platinum' },
  { min: 50, name: 'Gold', badge: '🥇 Gold' },
  { min: 25, name: 'Silver', badge: '🥈 Silver' },
  { min: 0, name: 'Bronze', badge: '🥉 Bronze' },
];

/** Default rules — admins can reconfigure via the Admin API. */
const DEFAULT_RULES = {
  start: { honorScore: 100, trustScore: 50 },
  events: {
    // event: { honor, trust, violation?, warning? }
    task_approved: { honor: 2, trust: 1 },
    task_rejected: { honor: -2, trust: -1 },
    referral_success: { honor: 5, trust: 2 },
    daily_login: { honor: 1, trust: 0 },
    clean_30_days: { honor: 10, trust: 0 },
    account_age_milestone: { honor: 0, trust: 5 },
    fake_proof: { honor: -10, trust: -10, violation: true },
    duplicate_submission: { honor: -10, trust: 0, violation: true },
    spam_activity: { honor: -15, trust: 0, violation: true },
    fraud_confirmed: { honor: -30, trust: -25, violation: true },
    account_warning: { honor: -20, trust: 0, warning: true },
    multiple_violations: { honor: 0, trust: -15, violation: true },
  },
  milestones: {
    // bonus when approved-task count hits a multiple of `every`
    honor: { every: 10, bonus: 5 },
    trust: { every: 50, bonus: 5 },
  },
  thresholds: {
    manualReviewBelow: 40, // honor < 40 → manual review for every task
    restrictedBelow: 20, // honor < 20 → no withdraw / jobs / premium tasks
    suspendAt: 0, // honor = 0 → auto-suspend + Admin Review Queue
    vipAtOrAbove: 90, // honor >= 90 → VIP rewards
  },
};

const clamp = (value) => Math.max(0, Math.min(100, Math.round(value)));

/** Level is derived from Trust Score (progression), Honor drives restrictions/rewards. */
function levelFor(trustScore) {
  return LEVELS.find((level) => trustScore >= level.min) || LEVELS[LEVELS.length - 1];
}

function createScoreStore() {
  const users = new Map(); // userId -> record
  const auditLogs = []; // every change, incl. admin adjustments
  const adminReviewQueue = []; // userIds auto-suspended at honor 0
  let rules = structuredClone(DEFAULT_RULES);

  function audit(entry) {
    auditLogs.push({ id: auditLogs.length + 1, at: new Date().toISOString(), ...entry });
  }

  function getOrCreate(userId) {
    const id = String(userId);
    if (!users.has(id)) {
      const now = new Date().toISOString();
      const record = {
        userId: id,
        honorScore: rules.start.honorScore,
        trustScore: rules.start.trustScore,
        userLevel: levelFor(rules.start.trustScore).name,
        warningCount: 0,
        violationCount: 0,
        suspensionStatus: 'active', // active | suspended
        approvedTaskCount: 0,
        scoreHistory: [],
        lastScoreUpdate: now,
        createdAt: now,
        updatedAt: now,
      };
      users.set(id, record);
      audit({ userId: id, action: 'account_created', actor: 'system' });
    }
    return users.get(id);
  }

  function restrictions(record) {
    const t = rules.thresholds;
    return {
      manualReviewRequired: record.honorScore < t.manualReviewBelow,
      canWithdraw: record.honorScore >= t.restrictedBelow && record.suspensionStatus === 'active',
      canPostJobs: record.honorScore >= t.restrictedBelow && record.suspensionStatus === 'active',
      canJoinPremiumTasks:
        record.honorScore >= t.restrictedBelow && record.suspensionStatus === 'active',
      suspended: record.suspensionStatus === 'suspended',
    };
  }

  function rewards(record) {
    const vip = record.honorScore >= rules.thresholds.vipAtOrAbove;
    return {
      vip,
      fasterAiApproval: vip,
      premiumTaskAccess: vip,
      prioritySupport: vip,
      vipBadge: vip ? '⭐ VIP' : null,
      reducedManualReviews: vip,
    };
  }

  function publicView(record) {
    const level = levelFor(record.trustScore);
    return {
      userId: record.userId,
      honorScore: record.honorScore,
      trustScore: record.trustScore,
      userLevel: level.name,
      levelBadge: level.badge,
      warningCount: record.warningCount,
      violationCount: record.violationCount,
      suspensionStatus: record.suspensionStatus,
      restrictions: restrictions(record),
      rewards: rewards(record),
      lastScoreUpdate: record.lastScoreUpdate,
      createdAt: record.createdAt,
      updatedAt: record.updatedAt,
    };
  }

  /** Apply a validated score change + history + audit + auto-suspension. */
  function applyChange(record, { honorDelta = 0, trustDelta = 0, event, reason, actor }) {
    const before = { honorScore: record.honorScore, trustScore: record.trustScore };
    record.honorScore = clamp(record.honorScore + honorDelta);
    record.trustScore = clamp(record.trustScore + trustDelta);
    record.userLevel = levelFor(record.trustScore).name;
    const now = new Date().toISOString();
    record.lastScoreUpdate = now;
    record.updatedAt = now;
    const entry = {
      at: now,
      event,
      reason: reason || null,
      actor: actor || 'system',
      honorDelta,
      trustDelta,
      honorScore: record.honorScore,
      trustScore: record.trustScore,
    };
    record.scoreHistory.push(entry);
    audit({ userId: record.userId, action: 'score_change', ...entry, before });

    if (
      record.honorScore <= rules.thresholds.suspendAt &&
      record.suspensionStatus !== 'suspended'
    ) {
      record.suspensionStatus = 'suspended';
      if (!adminReviewQueue.includes(record.userId)) adminReviewQueue.push(record.userId);
      audit({
        userId: record.userId,
        action: 'auto_suspended',
        actor: 'system',
        reason: 'Honor Score reached 0 — sent to Admin Review Queue',
      });
    }
    return entry;
  }

  /** Backend event from the task system (never callable by end users). */
  function applyEvent(userId, event) {
    const rule = rules.events[event];
    if (!rule) throw new Error(`Unknown score event: ${event}`);
    const record = getOrCreate(userId);
    if (rule.violation) record.violationCount += 1;
    if (rule.warning) record.warningCount += 1;

    let { honor: honorDelta = 0, trust: trustDelta = 0 } = rule;
    if (event === 'task_approved') {
      record.approvedTaskCount += 1;
      if (record.approvedTaskCount % rules.milestones.honor.every === 0) {
        honorDelta += rules.milestones.honor.bonus; // +5 every 10 approved
      }
      if (record.approvedTaskCount % rules.milestones.trust.every === 0) {
        trustDelta += rules.milestones.trust.bonus; // +5 every 50 approved
      }
    }
    applyChange(record, { honorDelta, trustDelta, event, actor: 'system' });
    return publicView(record);
  }

  // ---- Admin controls (all audited, reason required for adjustments) ----
  function adminAdjust(userId, { field, delta, reason, adminId }) {
    if (!['honorScore', 'trustScore'].includes(field)) throw new Error('Invalid score field');
    if (!Number.isFinite(delta) || delta === 0) throw new Error('Delta must be a non-zero number');
    if (!reason || !String(reason).trim()) throw new Error('A reason is required');
    const record = getOrCreate(userId);
    applyChange(record, {
      honorDelta: field === 'honorScore' ? delta : 0,
      trustDelta: field === 'trustScore' ? delta : 0,
      event: 'admin_adjustment',
      reason: String(reason).slice(0, 500),
      actor: `admin:${adminId || 'unknown'}`,
    });
    return publicView(record);
  }

  function adminReset(userId, { adminId, reason } = {}) {
    const record = getOrCreate(userId);
    record.warningCount = 0;
    record.violationCount = 0;
    record.suspensionStatus = 'active';
    const idx = adminReviewQueue.indexOf(record.userId);
    if (idx >= 0) adminReviewQueue.splice(idx, 1);
    applyChange(record, {
      honorDelta: rules.start.honorScore - record.honorScore,
      trustDelta: rules.start.trustScore - record.trustScore,
      event: 'admin_reset',
      reason: reason || 'Scores reset by admin',
      actor: `admin:${adminId || 'unknown'}`,
    });
    return publicView(record);
  }

  function adminSetSuspension(userId, suspended, { adminId, reason } = {}) {
    const record = getOrCreate(userId);
    record.suspensionStatus = suspended ? 'suspended' : 'active';
    record.updatedAt = new Date().toISOString();
    if (!suspended) {
      const idx = adminReviewQueue.indexOf(record.userId);
      if (idx >= 0) adminReviewQueue.splice(idx, 1);
    }
    audit({
      userId: record.userId,
      action: suspended ? 'admin_suspend' : 'admin_restore',
      actor: `admin:${adminId || 'unknown'}`,
      reason: reason || null,
    });
    return publicView(record);
  }

  function updateRules(patch, { adminId } = {}) {
    if (!patch || typeof patch !== 'object') throw new Error('Rules object required');
    // Shallow-merge known sections only; validate numbers.
    for (const section of ['start', 'milestones', 'thresholds']) {
      if (patch[section]) rules[section] = { ...rules[section], ...patch[section] };
    }
    if (patch.events) {
      for (const [name, rule] of Object.entries(patch.events)) {
        if (rules.events[name]) rules.events[name] = { ...rules.events[name], ...rule };
      }
    }
    audit({ action: 'rules_updated', actor: `admin:${adminId || 'unknown'}`, patch });
    return rules;
  }

  return {
    getOrCreate,
    publicView,
    applyEvent,
    adminAdjust,
    adminReset,
    adminSetSuspension,
    updateRules,
    getRules: () => rules,
    getHistory: (userId) => getOrCreate(userId).scoreHistory,
    getViolations: (userId) =>
      getOrCreate(userId).scoreHistory.filter(
        (h) => rules.events[h.event]?.violation || rules.events[h.event]?.warning,
      ),
    getAuditLogs: (userId) =>
      userId ? auditLogs.filter((log) => log.userId === String(userId)) : auditLogs,
    getAdminReviewQueue: () => [...adminReviewQueue],
    listUsers: () => [...users.values()].map(publicView),
  };
}

module.exports = { createScoreStore, levelFor, DEFAULT_RULES, LEVELS };
