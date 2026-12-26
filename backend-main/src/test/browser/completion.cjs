const { chromium } = require('../../../target/browser-tools/node_modules/playwright-core');
const assert = require('node:assert/strict');
const fs = require('node:fs');

const base = 'http://127.0.0.1:18082';

(async () => {
  fs.mkdirSync('target/completion-browser-results', { recursive: true });
  const browser = await chromium.launch({
    executablePath: 'C:/Program Files/Google/Chrome/Application/chrome.exe',
    headless: true
  });
  const errors = [];

  async function login(page, email) {
    await page.goto(base + '/login');
    await page.locator('input[name="username"]').fill(email);
    await page.locator('input[name="password"]').fill('BrowserTest123!');
    await page.getByRole('button', { name: 'Log in', exact: true }).click();
    await page.waitForURL('**/home');
  }

  try {
    const aliceCtx = await browser.newContext({ viewport: { width: 1440, height: 900 } });
    const bobCtx = await browser.newContext({ viewport: { width: 1440, height: 900 } });
    const alice = await aliceCtx.newPage();
    const bob = await bobCtx.newPage();
    alice.on('pageerror', err => errors.push('Alice: ' + err.message));
    bob.on('pageerror', err => errors.push('Bob: ' + err.message));

    // 1. Login & Daily Dashboard verification
    await login(alice, 'alice@browser.test');
    await alice.locator('#home-bty-score').waitFor();
    const homeHtml = await alice.content();
    assert(!homeHtml.includes('SECRET_BROWSER_JOURNAL_BODY_DO_NOT_LEAK'), 'Private journal leaked on /home!');
    assert.equal(await alice.locator('#home-journal-status').textContent(), 'Written today');
    assert.equal(await alice.locator('#home-pet-name').textContent(), 'Ember');
    await alice.locator('#home-daily-checkin-btn').click();
    await alice.locator('#home-daily-checkin-btn').waitFor({ state: 'visible' });
    await alice.waitForFunction(() => document.getElementById('home-daily-checkin-btn')?.disabled === true);
    assert(await alice.evaluate(() => document.documentElement.scrollWidth <= innerWidth), 'Home desktop overflow');
    await alice.screenshot({ path: 'target/completion-browser-results/home-desktop.png', fullPage: true });

    // 2. Virtual Pet verification
    await alice.goto(base + '/pet');
    await alice.locator('#petArtFrame svg').waitFor();
    await alice.locator('#petNameInput').fill('Nova');
    await alice.locator('#petRenameBtn').click();
    await alice.locator('#petRenameStatus').getByText(/Nova/).waitFor();
    await alice.locator('.pet-interact-btn[data-interaction="PAT"]').click();
    await alice.locator('#petNotice').getByText(/Nova/).waitFor();
    await alice.reload();
    assert.equal(await alice.locator('#petHeadingName').textContent(), 'Nova');
    assert.equal(await alice.locator('.pet-interact-btn[data-interaction="PAT"]').isDisabled(), true);
    await alice.screenshot({ path: 'target/completion-browser-results/pet-desktop.png', fullPage: true });

    // 3. Profile displays Companion + Health
    await alice.goto(base + '/profile');
    await alice.locator('.profile-pet-card').getByText('Nova').waitFor();
    await alice.screenshot({ path: 'target/completion-browser-results/profile-desktop.png', fullPage: true });

    // 4. Accountability Partner two-account flow on /rewards
    await alice.goto(base + '/rewards');
    await alice.locator('#leaderboardContainer .reward-leaderboard-row').first().waitFor();
    await alice.locator('#partnerEmail').fill('bob@browser.test');
    await alice.locator('#invitePartnerBtn').click();
    await alice.locator('#sentInvitationsContainer').getByText('Bob Karim').waitFor();

    await login(bob, 'bob@browser.test');
    await bob.goto(base + '/rewards');
    await bob.locator('#invitationsContainer').getByText('Alice Rahman').waitFor();
    await bob.locator('#invitationsContainer').getByRole('button', { name: 'Accept' }).click();
    await bob.locator('#partnersContainer').getByRole('heading', { name: 'Alice Rahman' }).waitFor();

    // Bob submits shared check-in
    await bob.locator('#partnersContainer').getByRole('button', { name: 'Check in together' }).click();
    await bob.locator('#partnersContainer').getByRole('button', { name: 'Checked in today' }).waitFor();

    // Alice reloads, submits shared check-in, confirms Bob's check-in, then ends partnership
    await alice.reload();
    await alice.locator('#partnersContainer').getByRole('button', { name: 'Check in together' }).click();
    await alice.locator('#partnersContainer').getByText('Both checked in today').waitFor();
    await alice.locator('#sharedHistoryContainer').getByText('Completed together').waitFor();
    await alice.locator('#sharedHistoryContainer').getByRole('button', { name: 'Confirm' }).click();
    await alice.locator('#sharedHistoryContainer').getByText('Confirmed by you').waitFor();
    await alice.screenshot({ path: 'target/completion-browser-results/rewards-active-desktop.png', fullPage: true });

    // Termination + preserved history
    await alice.locator('#partnersContainer').getByRole('button', { name: 'End partnership' }).click();
    await alice.locator('#endPartnershipDialog').waitFor({ state: 'visible' });
    await alice.locator('#confirmEndPartnershipBtn').click();
    await alice.locator('#pastPartnershipsContainer').getByText('Bob Karim').waitFor();
    await alice.locator('#pastPartnershipsContainer summary').click();
    await alice.locator('#pastPartnershipsContainer').getByText('Completed together').waitFor();

    // 5. Mobile responsiveness checks (390x844)
    await alice.setViewportSize({ width: 390, height: 844 });
    await alice.goto(base + '/rewards');
    await alice.locator('#pastPartnershipsContainer').getByText('Bob Karim').waitFor();
    assert(await alice.evaluate(() => document.documentElement.scrollWidth <= innerWidth), 'Rewards mobile overflow');
    await alice.screenshot({ path: 'target/completion-browser-results/rewards-mobile.png', fullPage: true });

    await alice.goto(base + '/home');
    await alice.locator('#home-bty-score').waitFor();
    assert(await alice.evaluate(() => document.documentElement.scrollWidth <= innerWidth), 'Home mobile overflow');
    await alice.screenshot({ path: 'target/completion-browser-results/home-mobile.png', fullPage: true });

    assert.deepEqual(errors, []);
    console.log('BROWSER E2E PASS: Dashboard, Virtual Pet, Profile, Accountability Partner (2 accounts), Leaderboard, Confirm/Question, Termination + Preserved History, Desktop & Mobile.');
  } finally {
    await browser.close();
  }
})().catch(err => {
  console.error('BROWSER E2E FAIL:', err);
  process.exitCode = 1;
});
