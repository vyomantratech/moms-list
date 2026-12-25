// Exercise the exact inline script in the packaged Hostinger page without opening any real tickets.
const fs = require('node:fs');
const assert = require('node:assert/strict');
const vm = require('node:vm');
const html = fs.readFileSync(process.argv[2], 'utf8');
const script = html.match(/<script>([\s\S]+?)<\/script>/)[1];
const ticket = '01234567-89ab-4cde-9012-3456789abcde';
function render(hash){
    const elements = {};
    for (const [,id] of html.matchAll(/ id="([^"]+)"/g)) elements[id] = {};
    vm.runInNewContext(script, {
        location:{hash}, document:{getElementById:id=>elements[id],querySelector:s=>(elements[s]={})},
        navigator:{clipboard:{writeText:value=>{elements.copied=value;}}}
    });
    return elements;
}
async function test(){
    for(const invalid of ['', '#broken', '#'+ticket+'extra', '#'+ticket+'%23Intent;']){
        assert.equal(render(invalid).open.href, undefined);
    }
    const person=render('#user-shopper_demo');
    assert.equal(person.open.href,'intent://join/user-shopper_demo#Intent;scheme=com.vyomantra.momslist;package=com.vyomantra.momslist;end');
    await person.copy.onclick();
    assert.equal(person.copied,'https://momslist.vyomantratech.com/join/#user-shopper_demo');
    assert.equal(render('#user-bad%23Intent').open.href,undefined);
    const page=render('#'+ticket);
    assert.equal(page.open.href,'intent://join/'+ticket+'#Intent;scheme=com.vyomantra.momslist;package=com.vyomantra.momslist;end');
    assert.equal(page.invite.hidden,false);
    assert.equal(page.missing.hidden,true);
    await page.copy.onclick();
    assert.equal(page.copied,'https://momslist.vyomantratech.com/join/#'+ticket);
    console.log('PASS browser handoff, copy fallback and malformed invitations');
}
test().catch(e=>{console.error(e);process.exitCode=1;});
