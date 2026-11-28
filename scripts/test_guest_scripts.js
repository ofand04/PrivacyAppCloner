// Runs the guest time-zone script in Node against known dates. Usage: TZ=UTC node scripts/test_guest_scripts.js
const fs = require('fs');
const path = require('path');
const vm = require('vm');
const assert = require('assert');

const template = fs.readFileSync(path.join(__dirname, '..', 'app/src/main/assets/guest/timezone.js'), 'utf8');
function run(zone, body) {
  const ctx = vm.createContext({ Intl, Date, Object, Math, parseInt, String, Number });
  vm.runInContext(template.replace('__TZ__', zone), ctx);
  return vm.runInContext(body, ctx);
}

const jan = 'new Date(Date.UTC(2024, 0, 15, 12, 0, 0))';
const jul = 'new Date(Date.UTC(2024, 6, 15, 12, 0, 0))';

assert.strictEqual(run('Asia/Tokyo', jan + '.getHours()'), 21);
assert.strictEqual(run('Asia/Tokyo', jan + '.getTimezoneOffset()'), -540);
assert.strictEqual(run('Asia/Tokyo', jan + '.getDate()'), 15);
assert.strictEqual(run('America/New_York', jan + '.getTimezoneOffset()'), 300);
assert.strictEqual(run('America/New_York', jul + '.getTimezoneOffset()'), 240);
assert.strictEqual(run('America/New_York', jul + '.getHours()'), 8);
assert.strictEqual(run('Europe/Berlin', jan + '.getHours()'), 13);
assert.strictEqual(run('Asia/Kolkata', jan + '.getMinutes()'), 30);
assert.strictEqual(run('Pacific/Auckland', 'new Date(Date.UTC(2024, 0, 15, 12)).getDay()'), 2); // Tue 01:00 local
assert.strictEqual(run('Asia/Tokyo', 'Intl.DateTimeFormat().resolvedOptions().timeZone'), 'Asia/Tokyo');
assert.strictEqual(run('Asia/Tokyo', 'new Intl.DateTimeFormat("en-US", {timeZone: "UTC", hour: "numeric", hour12: false}).format(' + jan + ')'), '12');
assert.strictEqual(run('Asia/Tokyo', jan + '.toLocaleTimeString("en-US", {hour12: false})'), '21:00:00');
assert.ok(/^Mon Jan 15 2024 21:00:00 GMT\+0900 \(Japan Standard Time\)$/.test(run('Asia/Tokyo', jan + '.toString()')),
          run('Asia/Tokyo', jan + '.toString()'));
assert.strictEqual(run('Asia/Tokyo', 'new Date(NaN).getHours()'), NaN);
assert.strictEqual(run('Asia/Tokyo', 'String(new Date(NaN))'), 'Invalid Date');
assert.strictEqual(run('Asia/Tokyo', jan + '.getTime()'), Date.UTC(2024, 0, 15, 12));            // instants never change
assert.strictEqual(run('Asia/Tokyo', jan + '.toISOString()'), '2024-01-15T12:00:00.000Z');       // UTC output never changes
// An unknown zone must leave the genuine behaviour untouched and must not throw.
assert.strictEqual(run('Not/AZone', jan + '.getHours()'), new Date(Date.UTC(2024, 0, 15, 12)).getHours());
console.log('guest script tests passed (host TZ=' + (process.env.TZ || 'default') + ')');
