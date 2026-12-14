import mineflayer from 'mineflayer';

const args = {};
const argv = process.argv.slice(2);
for (let i = 0; i < argv.length; i += 2) {
  args[argv[i].replace(/^--/, '')] = argv[i + 1];
}

const host = args.host || '127.0.0.1';
const port = Number(args.port || 25565);
const username = args.username || 'BotTest';
const expect = args.expect || 'spawn';
const expectText = args['expect-text'] || '';
const command = args.command || '';
const timeoutMs = Number(args.timeout || 90000);

const seen = [];
let finished = false;

function finish(status, detail) {
  if (finished) return;
  finished = true;
  console.log(`RESULT ${JSON.stringify({ status, detail, seen: seen.slice(-10) })}`);
  process.exit(status === 'PASS' ? 0 : 1);
}

function textOf(value) {
  if (value == null) return '';
  if (typeof value === 'string') return value;
  try {
    return value.toString();
  } catch {
    return JSON.stringify(value);
  }
}

const bot = mineflayer.createBot({
  host,
  port,
  username,
  auth: 'offline',
  version: args.version || false,
  hideErrors: false
});

setTimeout(() => finish('FAIL', `timeout after ${timeoutMs}ms waiting for ${expect}`), timeoutMs);

bot.on('message', (message) => {
  const text = textOf(message);
  seen.push(text);
  if (expectText && seen.some((line) => line.includes(expectText))) {
    finish('PASS', `saw expected text: ${expectText}`);
  }
});

bot.on('spawn', async () => {
  seen.push('spawned');
  if (expect !== 'spawn') {
    finish('FAIL', 'bot spawned but a kick was expected');
    return;
  }
  if (command) {
    await new Promise((resolve) => setTimeout(resolve, 1000));
    bot.chat(command);
    if (!expectText) {
      await new Promise((resolve) => setTimeout(resolve, 3000));
      finish('PASS', 'spawned and ran command');
    }
    return;
  }
  finish('PASS', 'spawned');
});

bot.on('kicked', (reason) => {
  const text = textOf(reason) || JSON.stringify(reason);
  seen.push(`kicked: ${text}`);
  if (expect === 'kick' && (!expectText || text.includes(expectText))) {
    finish('PASS', `kicked as expected: ${text.slice(0, 200)}`);
  } else {
    finish('FAIL', `unexpected kick: ${text.slice(0, 200)}`);
  }
});

bot.on('error', (error) => {
  const text = String(error && error.message ? error.message : error);
  seen.push(`error: ${text}`);
  if (expect === 'kick' && expectText && text.includes(expectText)) {
    finish('PASS', `kicked as expected via error: ${text.slice(0, 200)}`);
    return;
  }
  if (expect === 'kick' && seen.some((line) => line.includes(expectText))) {
    finish('PASS', 'kicked as expected');
    return;
  }
  finish('FAIL', `error: ${text.slice(0, 200)}`);
});

bot.on('end', (reason) => {
  const text = textOf(reason);
  seen.push(`end: ${text}`);
  if (expect === 'kick' && expectText && seen.some((line) => line.includes(expectText))) {
    finish('PASS', 'kicked as expected');
    return;
  }
  finish('FAIL', `connection ended (${text}) before expected outcome`);
});
