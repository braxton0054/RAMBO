import { useEffect, useState } from 'react';
import {
  APP_NAME,
  APP_TAGLINE,
  MAIN_DOMAIN,
  formatKes,
  type AppVersionInfo,
  type Plan,
  type ReleaseInfo,
  type User,
} from '@ramobo/shared';
import { api } from '../api';
import { Link } from '../router';

const features = [
  {
    title: 'School setup & admissions',
    body: 'Academic years, classes, streams, CBC learning areas, learners, guardians and staff assignments in one place.',
  },
  {
    title: 'Fees & payments',
    body: 'Fee structures, an append-only ledger, bursar reconciliation, receipts and school-owned M-Pesa and PayPal accounts.',
  },
  {
    title: 'CBC academics',
    body: 'Attendance, assessments, EE/ME/AE/BE rubrics, class-teacher submission, approval and published report cards.',
  },
  {
    title: 'Built for every screen',
    body: 'Web administration, Windows desktop and Android apps share one secure backend and sync automatically in the background.',
  },
];

const fallbackDownloads: ReleaseInfo[] = [
  {
    platform: 'WINDOWS',
    channel: 'STABLE',
    version: '0.1.0',
    fileName: 'ramobo-windows-setup.exe',
    url: '/downloads/ramobo-windows-setup.exe',
    sha256: null,
    sizeBytes: null,
    releaseNotes: 'RAMOBO Windows desktop build.',
    available: false,
    publishedAt: new Date().toISOString(),
  },
  {
    platform: 'ANDROID',
    channel: 'STABLE',
    version: '0.1.0',
    fileName: 'ramobo-android.apk',
    url: '/downloads/ramobo-android.apk',
    sha256: null,
    sizeBytes: null,
    releaseNotes: 'RAMOBO Android build.',
    available: false,
    publishedAt: new Date().toISOString(),
  },
];

function platformIcon(platform: string) {
  if (platform === 'WINDOWS') {
    return (
      <svg viewBox="0 0 24 24" aria-hidden="true" width="24" height="24">
        <path
          fill="currentColor"
          d="M3 5.5 10.6 4.4v7.1H3V5.5Zm8.7-1.3L21 2.5v9H11.7v-7.3ZM3 12.6h7.6v7.1L3 18.6v-6Zm8.7 0H21v9l-9.3-1.4v-7.6Z"
        />
      </svg>
    );
  }
  return (
    <svg viewBox="0 0 24 24" aria-hidden="true" width="24" height="24">
      <path
        fill="currentColor"
        d="M7.4 2h9.2A2.4 2.4 0 0 1 19 4.4v15.2A2.4 2.4 0 0 1 16.6 22H7.4A2.4 2.4 0 0 1 5 19.6V4.4A2.4 2.4 0 0 1 7.4 2Zm0 2a.4.4 0 0 0-.4.4v15.2c0 .2.2.4.4.4h9.2c.2 0 .4-.2.4-.4V4.4a.4.4 0 0 0-.4-.4H7.4Zm3.6 14h2v1.2h-2V18Z"
      />
    </svg>
  );
}

export default function HomePage({ session }: { session: User | null }) {
  const [plans, setPlans] = useState<Plan[]>([]);
  const [versionInfo, setVersionInfo] = useState<AppVersionInfo | null>(null);

  useEffect(() => {
    api.getPlans().then(setPlans).catch(() => undefined);
    api.getVersion().then(setVersionInfo).catch(() => undefined);
  }, []);

  const downloads = (versionInfo?.downloads ?? fallbackDownloads).filter(
    (release) => release.platform === 'WINDOWS' || release.platform === 'ANDROID',
  );

  return (
    <>
      <section className="hero">
        <div className="eyebrow">CBC School Management SaaS · Kenya</div>
        <h1>
          One secure workspace for every school, <span>without limits.</span>
        </h1>
        <p>
          {APP_NAME} brings admissions, academics, fees and parent communication into one
          multi-tenant platform built for private schools in Kenya. No fixed learner limits.
          No school subdomains. One trusted main domain.
        </p>
        <div className="hero-actions">
          <Link className="button primary" to={session ? (session.platformRole ? '/platform' : '/app') : '/register'}>
            {session ? 'Open your workspace' : 'Register your school'}
          </Link>
          <a className="button ghost" href="#downloads">
            Download the apps
          </a>
          {!session && (
            <Link className="button ghost" to="/login">
              Sign in
            </Link>
          )}
        </div>
        <p className="build-note">
          {APP_TAGLINE} · Main domain <code>{MAIN_DOMAIN.replace('https://', '')}</code>
          {versionInfo ? ` · Platform v${versionInfo.version}` : ''}
        </p>
      </section>

      <section id="downloads" className="section downloads">
        <div className="section-heading">
          <div>
            <div className="eyebrow">App download center</div>
            <h2>Install RAMOBO on desktop and mobile</h2>
          </div>
          <p>
            Official signed builds are published here from the release pipeline. Both apps sync
            queued changes automatically and update themselves in the background.
          </p>
        </div>
        <div className="download-grid">
          {downloads.map((artifact) => (
            <article className="download-card" key={artifact.platform}>
              <div className="platform-icon">{platformIcon(artifact.platform)}</div>
              <div>
                <h3>{artifact.platform === 'WINDOWS' ? 'RAMOBO for Windows' : 'RAMOBO for Android'}</h3>
                <p className="file-name">{artifact.fileName}</p>
                <p className="meta">
                  Version {artifact.version} · Signed release
                  {artifact.sizeBytes ? ` · ${(artifact.sizeBytes / (1024 * 1024)).toFixed(1)} MB` : ''}
                </p>
              </div>
              {artifact.available ? (
                <a className="button primary" href={artifact.url} download>
                  Download
                </a>
              ) : (
                <button className="button disabled" type="button" disabled>
                  Publishing soon
                </button>
              )}
            </article>
          ))}
        </div>
        <p className="fine-print">
          Signed Windows (.exe) and Android (.apk) artifacts are attached to the latest release by
          the release pipeline. Background auto-sync and signed background updates are built into
          all three clients; web updates apply automatically through the service worker.
        </p>
      </section>

      {plans.length > 0 && (
        <section id="plans" className="section">
          <div className="section-heading">
            <div>
              <div className="eyebrow">Simple school pricing</div>
              <h2>Three-month free trial on every plan</h2>
            </div>
            <p>
              Every approved school starts with a three-month trial. Choose monthly, quarterly or
              annual billing in KES. Optional modules are priced separately.
            </p>
          </div>
          <div className="pricing-grid">
            {plans.map((plan) => (
              <article className="pricing-card" key={plan.code}>
                <div className="eyebrow">{plan.name}</div>
                <div className="price">
                  {formatKes(plan.monthlyPriceKes)}
                  <span>/ month</span>
                </div>
                <p className="price-alt">
                  {formatKes(plan.quarterlyPriceKes)} quarterly · {formatKes(plan.annualPriceKes)} annually
                </p>
                <p className="plan-description">{plan.description}</p>
                <Link className="button ghost" to={`/register?plan=${plan.code}`}>
                  Start with {plan.name}
                </Link>
              </article>
            ))}
          </div>
        </section>
      )}

      <section id="features" className="section">
        <div className="section-heading">
          <div>
            <div className="eyebrow">Platform</div>
            <h2>Everything a growing school needs</h2>
          </div>
        </div>
        <div className="feature-grid">
          {features.map((feature) => (
            <article className="feature-card" key={feature.title}>
              <h3>{feature.title}</h3>
              <p>{feature.body}</p>
            </article>
          ))}
        </div>
      </section>
    </>
  );
}
