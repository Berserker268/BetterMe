/* Run with Playwright installed and ChallengeBrowserFixture listening on port 18083. */
const {chromium} = require(process.env.PLAYWRIGHT_MODULE || 'playwright');
const fs = require('fs'), path = require('path'), assert = require('assert/strict');
const BASE = 'http://127.0.0.1:18083';
const output = process.env.CHALLENGE_SCREENSHOTS || path.resolve('target/challenge-browser');
fs.mkdirSync(output,{recursive:true});
async function login(browser, name) {
  const context = await browser.newContext({viewport:{width:1440,height:1000}});
  const page = await context.newPage();
  await page.goto(BASE+'/login');
  await page.locator('[name=username]').fill(name+'@challenges.example');
  await page.locator('[name=password]').fill('ChallengeDemo123!');
  await page.getByRole('button',{name:'Log in',exact:true}).click();
  await page.waitForURL('**/home');
  await page.goto(BASE+'/goals?tab=challenges');
  await page.locator('#challenge-start').waitFor({state:'attached'});
  await page.waitForFunction(()=>document.querySelector('#challenge-start').value.length>0);
  return {context,page};
}
async function api(page,url,method='GET',body) {
  return page.evaluate(async({url,method,body})=>{
    const h={Accept:'application/json'};
    if(method!=='GET')h[document.querySelector('meta[name=csrf-header]').content]=document.querySelector('meta[name=csrf-token]').content;
    if(body)h['Content-Type']='application/json';
    const r=await fetch(url,{method,headers:h,body:body?JSON.stringify(body):undefined});return {status:r.status,data:await r.json()};
  },{url,method,body});
}
(async()=>{
  const browser=await chromium.launch({headless:true}); const errors=[];
  try {
    const alex=await login(browser,'alex'),jamie=await login(browser,'jamie');
    [alex.page,jamie.page].forEach(p=>p.on('pageerror',e=>errors.push(e.message)));
    const p=alex.page;
    p.on('response',async response=>{if(response.status()>=400 && response.url().includes('/challenges/api'))console.log('Challenge response',response.status(),await response.text());});
    await p.locator('#challenge-create-toggle').click();
    await p.waitForFunction(()=>[...document.querySelectorAll('.challenge-badge-picker img')].length===5 && [...document.querySelectorAll('.challenge-badge-picker img')].every(image=>image.complete&&image.naturalWidth>0));
    await p.locator('#challenge-title').fill('Seven days of reading');
    await p.locator('#challenge-description').fill('Read 20 pages each day. Share a small win with the group.');
    await p.locator('[name=badgeStyle][value=COMPASS]').check();
    await p.locator('#challenge-badge-name').fill('Page Pathfinder');
    await p.locator('#challenge-create-friends input[type=search]').fill('Jamie');
    await p.locator('#challenge-create-friends .challenge-friend-result').filter({hasText:'Jamie Demo'}).click();
    assert.equal(await p.locator('#challenge-create-friends [data-selected-friend]').count(),1);
    assert.equal(await p.locator('#challenge-create-friends input[type=checkbox]').count(),0);
    await p.screenshot({path:path.join(output,'create-desktop.png'),fullPage:true});
    await p.locator('#challenge-create button[type=submit]').click();
    try {await p.locator('#challenge-detail h2').getByText('Seven days of reading',{exact:true}).waitFor();}
    catch(e){console.error('Challenge form error:',await p.locator('#challenge-error').textContent());await p.screenshot({path:path.join(output,'browser-error.png'),fullPage:true});throw e;}
    const items=(await api(p,'/challenges/api')).data;
    const id=items.find(c=>c.title==='Seven days of reading').id;
    // The second account receives the invitation without reloading its page.
    await jamie.page.locator('#challenge-detail').getByRole('button',{name:'Accept challenge'}).waitFor({timeout:15000});
    await jamie.page.screenshot({path:path.join(output,'invitation-desktop.png'),fullPage:true});
    await jamie.page.getByRole('button',{name:'Accept challenge',exact:true}).click();
    await p.locator('#challenge-leaderboard tbody tr').filter({hasText:'Jamie Demo'}).waitFor();
    await p.locator('#challenge-checkin-note').fill('Finished my first 20 pages.');
    await p.locator('#challenge-checkin-photo').setInputFiles({name:'evidence.png',mimeType:'image/png',buffer:Buffer.from('iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAQAAAC1HAwCAAAAC0lEQVR42mP8/x8AAwMCAO+aNuoAAAAASUVORK5CYII=','base64')});
    await p.locator('#challenge-checkin-form button[type=submit]').click();
    await p.locator('#challenge-detail').getByText('Submitted today · pending approval from another member. No points awarded yet.',{exact:true}).waitFor();
    const pending=await api(p,`/challenges/api/${id}`);
    assert.equal(pending.data.challenge.points,0);
    assert.equal((await api(p,`/challenges/api/${id}/check-ins/${pending.data.checkIns[0].id}/approve`,'POST')).status,403);
    await jamie.page.getByRole('button',{name:/Approve Alex Demo check-in/}).waitFor({timeout:15000});
    await jamie.page.screenshot({path:path.join(output,'peer-review-desktop.png'),fullPage:true});
    await jamie.page.getByRole('button',{name:/Approve Alex Demo check-in/}).click();
    await p.locator('#challenge-detail').getByText('Approved! You earned 10 points for today.',{exact:true}).waitFor();
    await jamie.page.locator('#challenge-leaderboard tr').filter({hasText:'Alex Demo'}).getByText('10',{exact:true}).waitFor({timeout:15000});
    const result=await api(p,`/challenges/api/${id}`);
    assert.equal(result.data.challenge.points,10);
    assert.equal(result.data.challenge.badgeName,'Page Pathfinder');
    assert.equal(result.data.challenge.badgeIcon,'/images/challenge-badges/compass.png');
    assert.equal(result.data.members[0].name,'Alex Demo');
    const evidence=result.data.checkIns[0].photoUrl;assert.ok(evidence);
    assert.equal((await jamie.context.request.get(BASE+evidence)).status(),200);
    const taylor=await login(browser,'taylor');
    assert.equal((await taylor.context.request.get(BASE+evidence)).status(),404);
    await taylor.context.close();
    const invalid=await api(p,`/challenges/api/${id}/respond`,'POST',{accept:true});assert.equal(invalid.status,409);
    await p.screenshot({path:path.join(output,'leaderboard-desktop.png'),fullPage:true});
    await p.setViewportSize({width:390,height:844});
    await p.screenshot({path:path.join(output,'challenge-mobile.png'),fullPage:true});
    assert.ok(await p.evaluate(()=>document.documentElement.scrollWidth<=innerWidth),'Mobile page has horizontal overflow');
    await p.goto(BASE+'/profile');
    await p.locator('#profile-badges-title').scrollIntoViewIfNeeded();
    assert.ok(await p.locator('.profile-badge.is-locked').count()>=6);
    await p.screenshot({path:path.join(output,'profile-badges-mobile.png'),fullPage:true});
    await p.goto(BASE+'/rewards');
    await p.locator('.badge-locked').first().waitFor();
    await p.locator('#achievements-title').scrollIntoViewIfNeeded();
    await p.screenshot({path:path.join(output,'progress-badges-mobile.png'),fullPage:true});
    await p.goto(BASE+'/goals');
    await p.locator('#goals-panel input[name=title]').fill('Personal goal still works');
    await p.locator('#goals-panel .create-panel button[type=submit]').click();
    await p.locator('.goal-title').getByText('Personal goal still works',{exact:true}).waitFor();
    await p.goto(BASE+`/goals?tab=challenges&challenge=${id}`);
    await p.getByRole('button',{name:'Delete challenge',exact:true}).waitFor();
    assert.equal((await api(jamie.page,`/challenges/api/${id}`,'DELETE')).status,403);
    p.once('dialog',dialog=>dialog.accept());
    await p.getByRole('button',{name:'Delete challenge',exact:true}).click();
    await p.getByText('Challenge deleted.',{exact:true}).waitFor();
    await jamie.page.locator('#challenge-detail').getByText('Your next shared win starts here',{exact:true}).waitFor({timeout:15000});
    assert.equal((await api(p,`/challenges/api/${id}`)).status,404);
    assert.deepEqual(errors,[]);
    console.log('PASS: peer approval required, self-approval denied, live points, private evidence, creator-only confirmed deletion, mobile layout and personal goals; no page errors.');
  } finally {await browser.close();}
})().catch(e=>{console.error(e);process.exitCode=1;});
