// Optional live browser check. Install playwright-core outside the application.
// Arguments: playwright module directory, private runtime directory, evidence directory.
// Uses a fresh headless Chrome profile; no personal cookies or OAuth credentials.
const { chromium } = require(process.argv[2]);
const fs = require('node:fs');
const path = require('node:path');
const assert = require('node:assert/strict');
const config = JSON.parse(fs.readFileSync(path.join(process.argv[3], 'browser-login.json')));
const output = process.argv[4];
(async () => {
  const browser = await chromium.launch({ channel: 'chrome', headless: true });
  const results = [];
  try {
    const context = await browser.newContext({ viewport: { width: 1440, height: 1000 } });
    const page = await context.newPage();
    const errors = [];
    page.on('pageerror', error => errors.push(error.message));
    async function login(email) {
      await page.goto(config.url);
      await page.getByLabel('Email', {exact:true}).fill(email);
      await page.getByLabel('Password', {exact:true}).fill(config.password);
      await page.getByRole('button', {name:'Sign in', exact:true}).click();
      await page.getByRole('navigation', {name:'Academic ERP sections'}).waitFor();
    }
    await login(config.email);
    await page.getByRole('button', {name:'Create placement offer', exact:true}).click();
    await page.getByLabel('Organisation *', {exact:true}).selectOption('9001');
    await page.getByLabel('Job profile *', {exact:true}).fill('Browser viva engineer');
    await page.getByLabel('Job description *', {exact:true}).fill('Synthetic offer created through the actual React form.');
    await page.getByLabel('Maximum intake *', {exact:true}).fill('0');
    await page.getByRole('button', {name:'Create offer', exact:true}).click();
    await page.getByRole('alert').filter({hasText:'Check the highlighted fields'}).waitFor();
    results.push('Client validation rejects zero intake');
    await page.getByLabel('Maximum intake *', {exact:true}).fill('12');
    await page.getByLabel('Minimum grade (optional)', {exact:true}).fill('7.123456');
    for (const item of await page.getByRole('checkbox').all()) await item.check();
    const created = page.waitForResponse(r => r.url().endsWith('/api/placements') && r.request().method() === 'POST');
    await page.getByRole('button', {name:'Create offer', exact:true}).click();
    const response = await created;
    assert.equal(response.status(), 201);
    const offer = await response.json();
    assert.equal(offer.domains.length, 2); assert.equal(offer.specialisations.length, 2);
    assert.equal(offer.minimumGrade, 7.123456);
    await page.getByRole('heading', {name:`Placement #${offer.id} created`}).waitFor();
    fs.mkdirSync(output, {recursive:true});
    await page.screenshot({path:path.join(output, 'phase6-browser-success.png'), fullPage:true});
    results.push('React form loads options, submits 2+2 selections and decimal grade, displays saved response (201)');
    await page.getByRole('button', {name:'Create another offer'}).click();
    await page.getByLabel('Organisation *', {exact:true}).selectOption('9001');
    await page.getByLabel('Job profile *', {exact:true}).fill('Browser unrestricted');
    await page.getByLabel('Job description *', {exact:true}).fill('No domain, specialisation or grade restrictions.');
    await page.getByLabel('Maximum intake *', {exact:true}).fill('2');
    const emptyResponse = page.waitForResponse(r => r.url().endsWith('/api/placements') && r.request().method() === 'POST');
    await page.getByRole('button', {name:'Create offer', exact:true}).click();
    const empty = await emptyResponse; assert.equal(empty.status(), 201);
    const emptyOffer = await empty.json(); assert.deepEqual(emptyOffer.domains, []); assert.deepEqual(emptyOffer.specialisations, []); assert.equal(emptyOffer.minimumGrade, null);
    await page.getByRole('heading', {name:`Placement #${emptyOffer.id} created`}).waitFor();
    results.push('Create another resets selections; unrestricted offer persists (201)');
    await page.getByRole('button', {name:'Sign out', exact:true}).click();
    await page.getByRole('heading', {name:'Sign in to Academic ERP'}).waitFor();
    results.push('React logout returns to login');
    for (const email of [config.userEmail, config.adminEmail]) {
      await login(email);
      assert.equal(await page.getByRole('button', {name:'Create placement offer', exact:true}).count(), 0);
      results.push(`${email}: course screen available; placement navigation absent`);
      await page.getByRole('button', {name:'Sign out', exact:true}).click();
      await page.getByRole('heading', {name:'Sign in to Academic ERP'}).waitFor();
    }
    assert.deepEqual(errors, []);
    fs.writeFileSync(path.join(output, 'phase6-browser.json'), JSON.stringify({mode:'Automated headless Chrome against real Vite/Spring/H2, synthetic local identities', googleLoginVerified:false, results, pageErrors:errors, passed:true}, null, 2)+'\n');
    console.log('PASS: browser validation, two offers, logout and role-gated navigation.');
  } finally { await browser.close(); }
})().catch(error => { console.error(error); process.exitCode = 1; });
