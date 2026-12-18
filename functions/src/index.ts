import * as crypto from 'node:crypto';
import * as admin from 'firebase-admin';
import { onCall, HttpsError } from 'firebase-functions/v2/https';
import { onDocumentCreated } from 'firebase-functions/v2/firestore';
import { logger } from 'firebase-functions';

admin.initializeApp();

const DATABASE_ID = 'ai-studio-android-joybrows-2dfdffd2-4f7d-418a-931a-c3ef75e0bb69';
const db = admin.firestore();
db.settings({ databaseId: DATABASE_ID });

const ALLOWED_REPORT_CATEGORIES = new Set([
  'malware',
  'phishing',
  'scam',
  'gambling',
  'redirect',
  'ad',
  'tracker',
  'download',
]);

const ALLOWED_SYNC_DOC_TYPES = new Set([
  'settings',
  'preferences',
  'theme',
  'joy_shield_prefs',
  'notifications',
]);

function normalizeHost(rawHost: string): string {
  return rawHost
    .trim()
    .toLowerCase()
    .replace(/^https?:\/\//, '')
    .split('/')[0]
    .split('?')[0]
    .split(':')[0]
    .replace(/^www\./, '');
}

function isSafeHost(host: string): boolean {
  if (!host || host.length > 253) return false;
  if (/[?&=\\s/@]/.test(host)) return false;
  return /^[a-z0-9.-]+\.[a-z]{2,}$/.test(host);
}

function computeCanonicalPayload(category: string, version: number, domains: string[]): string {
  const sorted = [...new Set(domains.map(normalizeHost).filter(isSafeHost))].sort();
  return `${category}|${version}|${sorted.join(',')}`;
}

function sha256Hex(input: string): string {
  return crypto.createHash('sha256').update(input, 'utf8').digest('hex');
}

function signPayloadEcdsaP256(canonicalPayload: string): string {
  const privatePem = process.env.JOY_SHIELD_SIGNING_PRIVATE_KEY_PEM;
  if (!privatePem) {
    throw new HttpsError(
      'failed-precondition',
      'Missing server JOY_SHIELD_SIGNING_PRIVATE_KEY_PEM secret for threat bundle signing.'
    );
  }
  const signer = crypto.createSign('SHA256');
  signer.update(canonicalPayload, 'utf8');
  signer.end();
  return signer.sign(privatePem, 'base64');
}

// 1. Validate threat reports before submission / queue acceptance
export const validateThreatReport = onCall({ enforceAppCheck: true }, async (request) => {
  if (!request.auth) {
    throw new HttpsError('unauthenticated', 'Authentication required to submit threat reports.');
  }
  const rawHost = String(request.data?.reportedHost ?? '');
  const category = String(request.data?.category ?? '');
  const reason = String(request.data?.reason ?? '').trim();
  const host = normalizeHost(rawHost);

  if (!isSafeHost(host)) {
    throw new HttpsError('invalid-argument', 'Invalid or unsafe domain format.');
  }
  if (!ALLOWED_REPORT_CATEGORIES.has(category)) {
    throw new HttpsError('invalid-argument', 'Unsupported threat category.');
  }
  if (reason.length < 4 || reason.length > 500) {
    throw new HttpsError('invalid-argument', 'Reason must be between 4 and 500 characters.');
  }

  return {
    accepted: true,
    normalizedHost: host,
    category,
  };
});

// 2. Process incoming Firestore threat reports server-side
export const processThreatReport = onDocumentCreated(
  {
    document: 'security_reports/{reportId}',
    database: DATABASE_ID,
  },
  async (event) => {
    const snap = event.data;
    if (!snap) return;
    const data = snap.data();
    const host = normalizeHost(String(data.reportedHost ?? ''));
    const valid = isSafeHost(host) && ALLOWED_REPORT_CATEGORIES.has(String(data.category));

    await snap.ref.set(
      {
        status: valid ? 'verified' : 'rejected',
        processedAt: admin.firestore.FieldValue.serverTimestamp(),
      },
      { merge: true }
    );
    logger.info('Processed security report', { reportId: event.params.reportId, valid });
  }
);

// 3. Publish signed Threat Intelligence bundle (admin only)
export const publishThreatDatabase = onCall({ enforceAppCheck: true }, async (request) => {
  if (!request.auth?.token?.admin) {
    throw new HttpsError('permission-denied', 'Admin privileges required.');
  }
  const category = String(request.data?.category ?? '');
  const version = Number(request.data?.version ?? 0);
  const domains = Array.isArray(request.data?.domains) ? request.data.domains.map(String) : [];

  if (!category || !Number.isInteger(version) || version < 1) {
    throw new HttpsError('invalid-argument', 'Invalid category or version.');
  }

  const normalizedDomains = [...new Set(domains.map(normalizeHost).filter(isSafeHost))].sort();
  const canonical = computeCanonicalPayload(category, version, normalizedDomains);
  const sha256 = sha256Hex(canonical);
  const signature = signPayloadEcdsaP256(canonical);

  await db.doc(`threat_intelligence/${category}`).set({
    category,
    version,
    previousVersion: Math.max(0, version - 1),
    domains: normalizedDomains,
    removedDomains: [],
    sha256,
    signature,
    updatedAt: admin.firestore.FieldValue.serverTimestamp(),
  });

  await db.doc('app_config/latest').set(
    {
      securityDatabaseVersion: version,
      updatedAt: admin.firestore.FieldValue.serverTimestamp(),
    },
    { merge: true }
  );

  return { published: true, category, version, sha256 };
});

// 4. Generate signed manifest and incremental threat delta
export const generateThreatUpdate = onCall({ enforceAppCheck: true }, async (request) => {
  if (!request.auth?.token?.admin) {
    throw new HttpsError('permission-denied', 'Admin privileges required.');
  }
  const version = Number(request.data?.version ?? 1);
  const categories = Array.isArray(request.data?.categories)
    ? request.data.categories.map(String)
    : ['malware_domains', 'phishing_domains', 'scam_domains', 'gambling_domains'];

  const canonical = `manifest|${version}|${categories.sort().join(',')}`;
  const sha256 = sha256Hex(canonical);
  const signature = signPayloadEcdsaP256(canonical);

  await db.doc('threat_intelligence/manifest').set({
    category: 'manifest',
    version,
    previousVersion: Math.max(0, version - 1),
    domains: categories,
    removedDomains: [],
    sha256,
    signature,
    updatedAt: admin.firestore.FieldValue.serverTimestamp(),
  });

  return { generated: true, version, sha256 };
});

// 5. Validate client security database version and recommend update/rollback
export const validateSecurityVersion = onCall({ enforceAppCheck: true }, async (request) => {
  const clientVersion = Number(request.data?.clientVersion ?? 0);
  const configSnap = await db.doc('app_config/latest').get();
  const latestVersion = Number(configSnap.get('securityDatabaseVersion') ?? 100);
  const maintenanceMode = Boolean(configSnap.get('maintenanceMode') ?? false);

  return {
    clientVersion,
    latestVersion,
    updateAvailable: latestVersion > clientVersion,
    rollbackRecommended: clientVersion > latestVersion && latestVersion > 0,
    maintenanceMode,
  };
});

// 6. Sync sanitized user settings (explicitly strips sensitive fields)
export const syncUserSettings = onCall({ enforceAppCheck: true }, async (request) => {
  if (!request.auth) {
    throw new HttpsError('unauthenticated', 'Google Sign-In required for Joy Cloud sync.');
  }
  const docType = String(request.data?.docType ?? 'settings');
  if (!ALLOWED_SYNC_DOC_TYPES.has(docType)) {
    throw new HttpsError('invalid-argument', 'Disallowed sync document type.');
  }
  const rawPayload = String(request.data?.payloadJson ?? '{}');
  if (rawPayload.length > 32768) {
    throw new HttpsError('invalid-argument', 'Settings payload too large.');
  }
  if (/(browsingHistory|privateTabs|passwords|cookies|otpCode)/i.test(rawPayload)) {
    throw new HttpsError('invalid-argument', 'Sensitive browser data cannot be synced to cloud.');
  }

  await db.doc(`users/${request.auth.uid}/sync_docs/${docType}`).set({
    docType,
    payloadJson: rawPayload,
    schemaVersion: 1,
    updatedAt: admin.firestore.FieldValue.serverTimestamp(),
  });

  return { synced: true, docType };
});

// 7. Register installation metadata for update notification channels
export const registerInstallation = onCall({ enforceAppCheck: true }, async (request) => {
  if (!request.auth) {
    throw new HttpsError('unauthenticated', 'Sign-In required to register cloud installation.');
  }
  const installationId = String(request.data?.installationId ?? '').trim();
  const appVersion = String(request.data?.appVersion ?? '3.0.0').slice(0, 40);
  const securityDbVersion = Math.max(0, Number(request.data?.securityDbVersion ?? 0));
  const notificationsEnabled = Boolean(request.data?.notificationsEnabled ?? true);

  if (!installationId || installationId.length > 128) {
    throw new HttpsError('invalid-argument', 'Invalid installationId.');
  }

  await db.doc(`device_installations/${installationId}`).set({
    installationId,
    ownerUid: request.auth.uid,
    appVersion,
    securityDbVersion,
    notificationsEnabled,
    updatedAt: admin.firestore.FieldValue.serverTimestamp(),
  });

  return { registered: true, installationId };
});

// 8. Dispatch privacy-safe maintenance or security database update signal via FCM topic
export const maintenanceNotification = onCall({ enforceAppCheck: true }, async (request) => {
  if (!request.auth?.token?.admin) {
    throw new HttpsError('permission-denied', 'Admin privileges required.');
  }
  const topic = String(request.data?.topic ?? 'joy_security_updates');
  const title = String(request.data?.title ?? 'Joy Shield Security Update Available').slice(0, 100);
  const body = String(request.data?.body ?? 'A verified security database update is ready.').slice(0, 200);
  const eventType = String(request.data?.eventType ?? 'security_db_update');

  const messageId = await admin.messaging().send({
    topic,
    notification: { title, body },
    data: {
      eventType,
      action: 'refresh_threat_db',
    },
  });

  return { sent: true, messageId };
});
