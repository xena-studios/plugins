// A real client in a boot test (scripts/boot-test.sh's "client:" step): one mineflayer bot,
// Joiner, an operator through the boot's seeded ops.json (scripts/boot-seeds/client), joins
// with its client's language set to German and checks what unit tests can't, on the server it's
// given: messages sent to a player, a player-run command, tab completion, the reply in the
// client's language and in a new one after the client changes it, and a chat line in xSample's
// format, through the core's chat bridge. The server's side (the join
// and quit in the family's player cache, with the language) is xSample's PlatformCheck. Prints
// each check, then CLIENT PASS and exits 0, or CLIENT FAIL and exits 1.
//
//   node client.js <port> [--name Joiner] [--timeout 90] [--plugin xsample|xutilities|zchat|zchat-network|xmoney|xteleport|xbans|xbans-network|xvanish|xvanish-network|xvote|xvote-network|xmarket|xbackup|xrewind|xlimits|xlimbo|xlimbo-family|xlimbo-network|xplots|xstats|xstats-family|xstats-network|xmarket-death] [--zchat] [--xmoney] [--selectors]
//     [--version 1.21.11] [--forge xena:xsample] [--vote-port 8192] [--vote-token <token>] [--fabric] [--sponge] [--minestom] [--fixed-language]
//
// --plugin picks whose commands it checks: xSample's (the default), xUtilities' (/fly,
// /heal and /back, a teleport and its way back, and /gamemode's completion), or zChat's (a
// second client, Friend, who isn't an operator: chat in zChat's format, the filter, a mention
// with its sound, /msg and /reply between the two, with --selectors /msg to a target selector
// from Joiner and "@a" read as a name from Friend, and /togglechat in German), or zChat across a
// network (zchat-network: through a proxy with two servers, Friend moves to "game" with /server,
// and chat, /msg and /reply cross between the two), or xMoney's (Friend again: /eco and /balance in
// German, Joiner paying Friend with /pay and Friend hearing it, an overdraft refused, /baltop; with
// --zchat, zChat beside it with a format showing <balance>, and Joiner's chat line carrying it), or
// xTeleport's (Friend again: a home and /home, /tpa accepted and Friend arriving after the warmup,
// /rtp; with --xmoney, Friend paying for /spawn through xMoney), or xBans' (Friend again: a tempban
// kicks them and keeps them out until it ends, then lets them back in; a mute stops their chat, and
// with --zchat zChat's /msg too, until it's lifted; a kick; Joiner's replies in German), or xBans
// across a network (xbans-network: through a proxy with two servers, Friend on "game": a mute made on
// lobby stops Friend's chat on game, and a ban made on lobby takes Friend off the network and turns
// them away at the proxy), or xVanish's with zChat and xTeleport beside it (xvanish: Friend again, not
// an operator: Joiner vanishes, and Friend no longer has them in the tab list or the world, hears a
// fake quit, can't /tpa or /msg them nor complete their name, and mentioning them pings no one; a
// relog of Friend's keeps them hidden; showing again brings them back with a fake join), or xVanish
// across a network (xvanish-network: through a proxy with two servers, Friend and Watcher, an operator
// too, on "game": Joiner vanishes on lobby, Watcher's /vanish list on game names them as not on this
// server, Joiner switches to game and stays hidden from Friend, and shows again there), or
// xVote's (real Votifier v2 votes sent to --vote-port, signed with --vote-token: one for Friend
// before Friend has ever joined, paid as Friend joins; one for Joiner, paid at once; /vote in
// German; with --xmoney, the money reward in Joiner's /balance), or xVote across a network
// (xvote-network: the votes sent to the proxy's receiver, Friend paid on lobby as Friend first
// joins, then on game, where Friend moved, and Joiner on lobby), or xMarket's (with --xmoney: /shop's
// menus, a category and the amount screen clicked through to a purchase that xMoney debits, /sell
// hand that it credits, /shop buy and /worth, all in German), or xMarket's /sellgui with a death
// while it's open (xmarket-death: what has a price sold, the rest dropped once, nothing back), or xBackup's (Joiner builds, backs
// up and plans, stages and calls off a restore of the world, all in German, with /backup's
// completion; Friend, no operator, is refused), or xLimits' (with xlimits/bukkit's
// boot seed, a cap of 3 cows and 1 hopper per chunk: /xlimits here in German, three cows
// summoned then a spawn egg refused with the player told why, one hopper placed and a second
// refused and gone), or xLimbo's as a network's fallback (xlimbo: Joiner lands on the limbo's
// floor without a teleport, is welcomed and shown the action bar's hint in German, can't see
// Friend, and /join goes out with its cooldown), or xLimbo as a world on a server with xTeleport and
// xVanish beside it (xlimbo-family, send-back.via: teleport: Joiner sets xTeleport's spawn and sends
// Friend into limbo in adventure mode; Joiner, vanished, follows and isn't counted for Friend;
// Friend's /join takes them back through xTeleport's spawn, their game mode given back), or xLimbo's
// companion on Velocity (xlimbo-network, xlimbo/velocity/network.sh: Joiner on lobby; the boot stops
// lobby, and the proxy sends Joiner to the limbo server, game, telling them why in German, instead
// of off the network; the boot starts lobby again, and the limbo's queue sends Joiner back to it on
// the proxy's word), or xPlots'
// (Joiner makes a field of two plots beside them, rents one through its sign and menu, paid through xMoney with --xmoney; Friend, no operator, can't break a block in it
// until Joiner adds them with /plots add; and with --xmoney, xTeleport beside it lists the plot home
// in /homes and /home takes Joiner there; all in German), or xStats keeping the family's stats
// (xstats-family: Joiner chats through zChat, goes home through xTeleport, buys and sells through
// xMarket, rolls back through xRewind and kicks Friend through xBans; each stat's leaderboard then
// has the player counted).
//
// The same scenarios run on Fabric (scripts/boot-fabric.sh's "client:" step, which adds --fabric):
// a check that differs there by design takes Fabric's side, as each says (xUtilities' /back,
// xSample's English-only sandbox). --fixed-language is for a server that keeps no client
// language (none of ours now: Fabric on 1.20.1 reads it through the core's players mixin): Joiner
// reads English there, so each reply expected in German is expected in English, and changes of
// language aren't checked.
//
// And on Sponge (scripts/boot-sponge.sh's "client:" step, which adds --sponge): Sponge's checks
// take Fabric's side where Sponge has the same design (no teleport event for xUtilities' /back,
// languages compared every 5 seconds), and their own where it differs, as each says.
//
// And on Minestom (scripts/boot-minestom.sh's "client:" step, which adds --minestom), in the test
// server (core/platform-minestom/server): a flat floor of stone, Joiner an operator through its
// ops.json, and only the vanilla commands it provides (/tp, /kill, /stop). Its checks take
// Sponge's side where Minestom has the same design, as each says.
//
// The Minecraft version is the server's own (mineflayer asks it first), so one script runs
// from Spigot 1.8.8 to the newest version mineflayer speaks; --version sets it instead, for a
// proxy, which speaks every version and answers a ping with the newest. --forge sends a plugin
// message on that channel as soon as the client spawns, as a hacked client could, for the proxy
// boot tests: the proxy must drop it (scripts/boot-proxy.sh).
const mineflayer = require('mineflayer')

const port = Number(process.argv[2])
const option = (name, fallback) => { const i = process.argv.indexOf(name); return i > 0 ? process.argv[i + 1] : fallback }
const username = option('--name', 'Joiner')
const timeout = Number(option('--timeout', 90)) * 1000
const plugin = option('--plugin', 'xsample')
const version = option('--version', false)
const forge = option('--forge', null)
const withZChat = process.argv.includes('--zchat')
const withXMoney = process.argv.includes('--xmoney')
// zChat's /msg takes target selectors there (Paper, Fabric, NeoForge, Forge, Sponge): --plugin zchat checks them.
const withSelectors = process.argv.includes('--selectors')
const votePort = Number(option('--vote-port', 8192))
const voteToken = option('--vote-token', '')
// The server is Fabric (scripts/boot-fabric.sh passes it): a few checks differ there by design.
const onFabric = process.argv.includes('--fabric')
// The server is Sponge (scripts/boot-sponge.sh passes it).
const onSponge = process.argv.includes('--sponge')
// The server is Minestom's test server (scripts/boot-minestom.sh passes it).
const onMinestom = process.argv.includes('--minestom')
// How long a client's change of language takes to reach the server's messages. Fabric API has no
// event for it, so the core compares the players' languages every FabricFamily.LANGUAGE_CHECK
// (5 seconds): a change shows within one of those, plus a margin for a slow tick. Sponge's player
// cache compares them every 5 seconds too (the client-settings event changed shape between API lines).
const languageChange = onFabric || onSponge ? 7000 : 2000
// The server reads no client language: Joiner reads the default, English.
const fixedLanguage = process.argv.includes('--fixed-language')
// What Joiner, whose client is in German, should read: the German, or with --fixed-language the
// English every player reads there.
const de = (german, english) => (fixedLanguage ? english : german)
const sleep = (ms) => new Promise((resolve) => setTimeout(resolve, ms))
const failures = []
const heard = []

// German from the start: in the configuration phase's settings (1.20.2 on, clientSettings) and in
// the ones mineflayer sends as it logs in, which it reads from bot.settings once its plugins load.
const bot = mineflayer.createBot({ host: '127.0.0.1', port, username, auth: 'offline', version, clientSettings: { locale: 'de_de' } })
bot.once('inject_allowed', () => { bot.settings.locale = 'de_de' })
// What a client shows: a signed chat message's unsigned content when the server sent one (a
// chat plugin's format on Paper), which mineflayer's messagestr leaves out.
bot.on('message', (msg) => heard.push((msg.unsigned || msg).toString()))
// The command tree the server sends (1.13 on), the last one: what the client hints and completes from.
let commandTree = null
bot._client.on('declare_commands', (packet) => { commandTree = packet })
bot.on('kicked', (reason) => fail(`kicked: ${JSON.stringify(reason).slice(0, 300)}`, true))
bot.on('error', (e) => fail(`client error: ${e.message}`, true))
const deadline = setTimeout(() => fail(`not done within ${timeout / 1000} s`, true), timeout)

function check (name, passed, why) {
  console.log(`${passed ? 'ok  ' : 'FAIL'} ${name}${passed ? '' : `: ${why}`}`)
  if (!passed) failures.push(`${name}: ${why}`)
}

function fail (why, stop) {
  failures.push(why)
  console.log(`FAIL ${why}`)
  if (stop) finish()
}

// Waits for a chat line containing `text` after `from` lines, for up to `ms`.
async function hear (text, from, ms = 8000) {
  for (let waited = 0; waited < ms; waited += 100) {
    const line = heard.slice(from).find((l) => l.includes(text))
    if (line) return line
    await sleep(100)
  }
  return null
}

async function command (line, expect, name) {
  const from = heard.length
  bot.chat(line)
  const got = await hear(expect, from)
  check(name, got != null, `no chat line with "${expect}" after ${line}; heard: ${JSON.stringify(heard.slice(from)).slice(0, 400)}`)
}

// 1.13+ answers with objects ({ match, tooltip }), older servers with strings. A moment's pause
// first, as a player's typing has: Velocity drops a request that comes within 10 ms of the last
// (its tab-complete-rate-limit), which a bot asking right after an answer would.
// The names of the arguments right under the command `literal` in the tree the client was sent,
// or null without a tree (before 1.13) or without that command.
function argumentNames (literal) {
  if (!commandTree) return null
  const nodes = commandTree.nodes
  const name = (node) => (typeof node.extraNodeData === 'string' ? node.extraNodeData : node.extraNodeData?.name)
  const root = nodes[commandTree.rootIndex]
  const command = root?.children.map((i) => nodes[i]).find((node) => name(node) === literal)
  return command ? command.children.map((i) => name(nodes[i])) : null
}

async function completions (text) {
  await sleep(250)
  const matches = await bot.tabComplete(text, false, false, 8000)
  return matches.map((m) => (typeof m === 'string' ? m : m.match).replace(/^\//, ''))
}

// xUtilities as a player uses it, replies drawn from its lang/de.yml, then lang/en.yml.
async function xutilities () {
  await command('/fly', de('Fliegen', 'Flight'), '/fly answers the player in German')
  await command('/heal', de('geheilt', 'healed'), '/heal answers the player in German')
  const modes = await completions('/gamemode ')
  check('tab completion of /gamemode', ['survival', 'creative'].every((m) => modes.includes(m)), `/gamemode  completed to ${JSON.stringify(modes)}`)
  if (onFabric || onSponge || onMinestom) {
    // Fabric has no teleport event (and on Sponge, xUtilities doesn't listen to its move event; Minestom has none), so /back remembers deaths there, not vanilla's /tp (the
    // docs' platform table): away with /tp, die there, respawn, and /back returns to the spot.
    // 100 blocks: a respawn lands anywhere within the spawn radius (10 by default) of the world's
    // spawn, so the death spot has to be well beyond that for "respawned away" to mean something.
    await command(`/tp ${username} ~ ~ ~100`, 'Teleported', 'vanilla /tp moves the player away')
    await sleep(1500)
    const died = bot.entity.position.clone()
    await command('/back', de('Du hast keinen Ort, zu dem du zurückkehren kannst.', 'You have nowhere to go back to.'), "/back doesn't hear vanilla /tp on Fabric")
    bot.chat(`/kill ${username}`)
    await new Promise((resolve) => bot.once('spawn', resolve))
    await sleep(1500)
    const flat = (a, b) => Math.sqrt((a.x - b.x) ** 2 + (a.z - b.z) ** 2)
    check('the player respawned away from where they died', flat(bot.entity.position, died) > 60, `at ${bot.entity.position}, died at ${died}`)
    await command('/back', de('Zurück zu deinem vorherigen Ort', 'Teleported back to your previous location'), '/back after a death')
    await sleep(1000)
    check('/back took the player to where they died', flat(bot.entity.position, died) < 1.5, `at ${bot.entity.position}, died at ${died}`)
  } else {
    // A teleport by a command, which /back remembers, then /back to where the player was.
    const before = bot.entity.position.y
    bot.chat(`/tp ${username} ~ ~10 ~`)
    await sleep(1500)
    await command('/back', 'Zurück zu deinem vorherigen Ort', '/back after a teleport')
    await sleep(1000)
    check('/back took the player back', Math.abs(bot.entity.position.y - before) < 1.5, `y ${bot.entity.position.y}, before the teleport ${before}`)
  }
  // /afk, then turning the camera ends it: players' cameras are read every 5 seconds, from the
  // first join on (after up to 5 seconds), so it's heard within about 10.
  await command('/afk', de('Du bist jetzt AFK.', "You're now AFK."), '/afk marks the player AFK')
  const turned = heard.length
  await bot.look(bot.entity.yaw + 1.5, 0.3, true)
  check('turning the camera ends AFK', await hear(de('Du bist nicht mehr AFK.', "You're no longer AFK."), turned, 15000) != null,
    `heard ${JSON.stringify(heard.slice(turned)).slice(0, 400)}`)
  // Before 1.12 the server reads a client's language only as it joins (DECISIONS.md, "A real client").
  const [major, minor] = (bot.version || '1.8').split('.').map(Number)
  if ((major > 1 || minor >= 12) && !fixedLanguage) {
    bot.setSettings({ locale: 'en_us' })
    await sleep(languageChange)
    await command('/fly', 'Flight', '/fly answers in the language the client changed to (English)')
  }
  finish()
}

// zChat between two players: Joiner (an operator, in German) and Friend (not one, so the filter
// and the cooldown apply to them).
async function zchat () {
  const friend = mineflayer.createBot({ host: '127.0.0.1', port, username: 'Friend', auth: 'offline', version: false })
  const friendHeard = []
  let friendSounds = 0
  let joinerSounds = 0
  friend.on('message', (msg) => friendHeard.push((msg.unsigned || msg).toString()))
  friend.on('soundEffectHeard', () => { friendSounds++ })
  friend.on('hardcodedSoundEffectHeard', () => { friendSounds++ })
  bot.on('soundEffectHeard', () => { joinerSounds++ })
  bot.on('hardcodedSoundEffectHeard', () => { joinerSounds++ })
  friend.on('error', (e) => fail(`Friend's client error: ${e.message}`, true))
  await new Promise((resolve) => friend.once('spawn', resolve))
  await sleep(2000)
  const friendHears = async (text, from, ms = 8000) => {
    for (let waited = 0; waited < ms; waited += 100) {
      if (friendHeard.slice(from).some((l) => l.includes(text))) return true
      await sleep(100)
    }
    return false
  }
  // Chat in zChat's default format, drawn once: both players see the same line.
  let from = friendHeard.length
  const line = `${username}: hello from the client`
  await command('hello from the client', line, "chat in zChat's format, to the sender")
  check('chat in zChat\'s format, to another player', await friendHears(line, from), `Friend heard ${JSON.stringify(friendHeard.slice(from))}`)
  // The filter, on a player without its bypass.
  let mine = heard.length
  friend.chat('you badword1 there')
  check('the filter censors a word', await hear('Friend: you ******** there', mine) != null, `heard ${JSON.stringify(heard.slice(mine))}`)
  // A mention: highlighted, and the mentioned player hears the ping.
  await sleep(3500)
  mine = heard.length
  const before = joinerSounds
  friend.chat(`hey ${username.toLowerCase()} look`)
  check('a mention is highlighted', await hear(`Friend: hey @${username} look`, mine) != null, `heard ${JSON.stringify(heard.slice(mine))}`)
  await sleep(1500)
  check('the mentioned player hears the ping', joinerSounds > before, `${joinerSounds - before} sounds`)
  // /msg and /reply between the two.
  from = friendHeard.length
  await command('/msg Friend psst over here', 'You → Friend: psst over here', '/msg shows the sender their line')
  check('/msg reaches the other player', await friendHears(`${username} → You: psst over here`, from), `Friend heard ${JSON.stringify(friendHeard.slice(from))}`)
  mine = heard.length
  friend.chat('/r got it')
  check('/reply answers the last message', await hear('Friend → You: got it', mine) != null, `heard ${JSON.stringify(heard.slice(mine))}`)
  if (withSelectors) {
    // A target selector, from an operator: brackets and all, it reaches zChat (on the mod
    // platforms Brigadier's word would stop at "@") and names Friend.
    from = friendHeard.length
    await command('/msg @a[name=Friend,limit=1] by selector', 'You → Friend: by selector', '/msg takes a target selector from an operator')
    check("a selector's /msg reaches the player it names", await friendHears(`${username} → You: by selector`, from), `Friend heard ${JSON.stringify(friendHeard.slice(from))}`)
    // Not from a player who isn't one: "@a" is a name, and no one has it.
    from = friendHeard.length
    friend.chat('/msg @a to everyone')
    check("a non-operator's \"@a\" is a name, not everyone", await friendHears('No player called @a is online.', from), `Friend heard ${JSON.stringify(friendHeard.slice(from))}`)
  }
  // Caps and advertising (#408), on Friend, who has neither bypass. Past the cooldown first.
  await sleep(3500)
  mine = heard.length
  friend.chat('WHY IS EVERYONE SO QUIET')
  check('a message in capitals is lowered', await hear('Friend: why is everyone so quiet', mine) != null, `heard ${JSON.stringify(heard.slice(mine))}`)
  await sleep(3500)
  mine = heard.length
  friend.chat('join play.other.net now')
  check('an address is censored', await hear('Friend: join ************** now', mine) != null, `heard ${JSON.stringify(heard.slice(mine))}`)
  check('staff are alerted to it, in their language', await hear(de('Friend wollte play.other.net bewerben', 'Friend tried to advertise play.other.net'), mine) != null, `heard ${JSON.stringify(heard.slice(mine))}`)
  // [item] and [inv] (#407): Minestom's test server has no /give, nor menus.
  if (!onMinestom) {
    bot.chat(`/give ${username} diamond_sword`)
    let sword = null
    for (let waited = 0; waited < 8000 && !sword; waited += 200) {
      await sleep(200)
      sword = bot.inventory.items().find((i) => i.name === 'diamond_sword')
    }
    check('the client is given a sword to hold', sword != null, `has ${JSON.stringify(bot.inventory.items().map((i) => i.name))}`)
    if (sword) bot.setQuickBarSlot(sword.slot - 36)
    await sleep(1000)
    from = friendHeard.length
    const raw = []
    const listen = (msg) => raw.push(JSON.stringify((msg.unsigned || msg).json))
    friend.on('message', listen)
    bot.chat('look [item]')
    check('[item] shows the held item to another player', await friendHears(`${username}: look [Diamond Sword]`, from), `Friend heard ${JSON.stringify(friendHeard.slice(from))}`)
    // Before 1.13 Spigot can't write an item's data, so the hover is the item's name as text (docs: Items in chat).
    const [itemMajor, itemMinor] = (bot.version || '1.8').split('.').map(Number)
    const itemHover = itemMajor > 1 || itemMinor >= 13
      ? (j) => j.includes('show_item') && j.includes('diamond_sword')
      : (j) => j.includes('show_text') && j.includes('Diamond Sword')
    check("[item]'s line carries the item's hover", raw.some(itemHover), `lines ${raw.join(' | ').slice(0, 600)}`)
    raw.length = 0
    from = friendHeard.length
    bot.chat('my stuff [inv]')
    check('[inv] shows a link to the inventory', await friendHears(`${username}: my stuff [${username}'s inventory]`, from), `Friend heard ${JSON.stringify(friendHeard.slice(from))}`)
    const view = raw.map((j) => j.match(/\/zchat view (\d+)/)).find((m) => m)
    check("[inv]'s link runs /zchat view", view != null, `lines ${raw.join(' | ').slice(0, 600)}`)
    friend.removeListener('message', listen)
    if (view) {
      const opened = new Promise((resolve) => { friend.once('windowOpen', resolve); setTimeout(() => resolve(null), 8000) })
      friend.chat(`/zchat view ${view[1]}`)
      const window = await opened
      const items = window ? window.slots.slice(0, 45).filter(Boolean).map((i) => i.name) : []
      check('the view opens for another player with what the sender carried', items.includes('diamond_sword'), `window ${window?.title}, items ${JSON.stringify(items)}`)
      if (window) {
        // Read-only: taking the sword leaves it where it was.
        const slot = window.slots.findIndex((i, n) => i && n < 45 && i.name === 'diamond_sword')
        try { await friend.clickWindow(slot, 0, 0) } catch {}
        await sleep(1000)
        check('nothing can be taken from the view', !friend.inventory.items().some((i) => i.name === 'diamond_sword'), `Friend has ${JSON.stringify(friend.inventory.items().map((i) => i.name))}`)
        try { friend.closeWindow(window) } catch {}
      }
    }
  }
  // A reply from zChat's lang/de.yml.
  await command('/togglechat', de('ausgeblendet', 'hidden'), "/togglechat answers in the client's language (German)")
  await command('/togglechat', de('angezeigt', 'shown'), '/togglechat again shows chat')
  try { friend.quit() } catch {}
  finish()
}

// xMoney between two players: Joiner (an operator, in German) pays Friend (not one, in English).
async function xmoney () {
  const friend = mineflayer.createBot({ host: '127.0.0.1', port, username: 'Friend', auth: 'offline', version: false })
  const friendHeard = []
  friend.on('message', (msg) => friendHeard.push((msg.unsigned || msg).toString()))
  friend.on('error', (e) => fail(`Friend's client error: ${e.message}`, true))
  await new Promise((resolve) => friend.once('spawn', resolve))
  await sleep(2000)
  const friendHears = async (text, from, ms = 8000) => {
    for (let waited = 0; waited < ms; waited += 100) {
      if (friendHeard.slice(from).some((l) => l.includes(text))) return true
      await sleep(100)
    }
    return false
  }
  // Replies from xMoney's lang/de.yml, amounts in the currency's own format.
  await command(`/eco give ${username} 100`, `${username} $100.00`, "/eco give answers the operator in German")
  await command('/balance', de('Kontostand: $100.00', 'Balance: $100.00'), "/balance answers in the client's language (German)")
  // Joiner pays Friend: both sides told, the money moved.
  let from = friendHeard.length
  await command('/pay Friend 12.5', de('Gesendet: $12.50 an Friend. Dir bleiben $87.50.', 'Sent $12.50 to Friend. You have $87.50 left.'), '/pay tells the payer what they sent and have left')
  check('/pay tells whoever is paid', await friendHears(`Received $12.50 from ${username}.`, from), `Friend heard ${JSON.stringify(friendHeard.slice(from))}`)
  from = friendHeard.length
  friend.chat('/balance')
  check("the money reached the other player's balance", await friendHears('Balance: $12.50', from), `Friend heard ${JSON.stringify(friendHeard.slice(from))}`)
  from = friendHeard.length
  friend.chat(`/pay ${username} 1000`)
  check('a payment over the balance is refused', await friendHears("You don't have $1,000.00. You have $12.50.", from), `Friend heard ${JSON.stringify(friendHeard.slice(from))}`)
  await command('/baltop', ` ${username} $87.50`, '/baltop lists the payer with what they have left')
  if (withZChat) {
    // zChat's format with xMoney's <balance>, through zChat's placeholder seam.
    from = friendHeard.length
    await command('rich now', `[$87.50] ${username}: rich now`, "the sender's balance in zChat's format, to the sender")
    check("the sender's balance in zChat's format, to another player", await friendHears(`[$87.50] ${username}: rich now`, from), `Friend heard ${JSON.stringify(friendHeard.slice(from))}`)
  }
  try { friend.quit() } catch {}
  finish()
}

// xTeleport between two players: Joiner (an operator, in German, so no warmup or cooldown) sets a
// home and goes back to it, accepts Friend's /tpa (Friend isn't one: a real warmup, then Friend
// arrives beside Joiner), and /rtp's search sends Joiner somewhere new. With --xmoney, xMoney beside
// it and /spawn costing 5: Friend is given 10, pays for /spawn, and has 5 left; and with that seed's
// config (teleports.countdown: both, combat.own-tag: 5), Friend's warmup shows a boss bar that goes
// once they arrive (1.9 on), and Joiner hitting Friend stops Friend's /spawn (not on Minestom, whose
// test server has no combat).
async function xteleport () {
  const friend = mineflayer.createBot({ host: '127.0.0.1', port, username: 'Friend', auth: 'offline', version: false })
  const friendHeard = []
  const friendBars = []
  friend.on('message', (msg) => friendHeard.push((msg.unsigned || msg).toString()))
  friend.on('bossBarCreated', (bar) => friendBars.push(['created', String(bar.title ?? '')]))
  friend.on('bossBarDeleted', (bar) => friendBars.push(['deleted', String(bar.title ?? '')]))
  friend.on('error', (e) => fail(`Friend's client error: ${e.message}`, true))
  await new Promise((resolve) => friend.once('spawn', resolve))
  await sleep(2000)
  const friendHears = async (text, from, ms = 10000) => {
    for (let waited = 0; waited < ms; waited += 100) {
      if (friendHeard.slice(from).some((l) => l.includes(text))) return true
      await sleep(100)
    }
    return false
  }
  // No mobs: a slime in the random world that kills Joiner or Friend respawns them elsewhere, which
  // the position checks below then read as the plugin's doing. Minestom's test server has no
  // /difficulty, nor mobs.
  if (!onMinestom) await command('/difficulty peaceful', 'Peaceful', 'no mobs to get in the way')
  const distance = (a, b) => Math.sqrt((a.x - b.x) ** 2 + (a.z - b.z) ** 2)
  // A home, then away with vanilla /tp, then /home brings Joiner back: replies from lang/de.yml.
  await command('/sethome base', de('Zuhause gesetzt: base.', 'Set home base.'), '/sethome answers the player in German')
  const home = bot.entity.position.clone()
  // Somewhere to stand 40 blocks away, at the same height: off a hill the fall can kill Joiner
  // (Spigot 1.8.8 on #349), and a respawn reads as /home failing. Minestom's floor is flat.
  if (!onMinestom) {
    bot.chat('/fill ~-1 ~ ~39 ~1 ~2 ~41 minecraft:air')
    await sleep(500)
    bot.chat('/setblock ~ ~-1 ~40 minecraft:stone')
    await sleep(500)
  }
  bot.chat(`/tp ${username} ~ ~ ~40`)
  await sleep(1500)
  check('vanilla /tp moved the player away', distance(bot.entity.position, home) > 30, `at ${bot.entity.position}, home ${home}`)
  await command('/home base', de('Willkommen in base.', 'Welcome to base.'), '/home teleports and says so in German')
  await sleep(1000)
  check('/home brought the player back', distance(bot.entity.position, home) < 1.5, `at ${bot.entity.position}, home ${home}`)
  await command('/homes', de('Deine Zuhause (1/', 'Your homes (1/'), '/homes lists the home')
  // Friend asks to come to Joiner; Joiner accepts; Friend waits out the warmup and arrives.
  let from = friendHeard.length
  let mine = heard.length
  friend.chat(`/tpa ${username}`)
  check('/tpa tells whoever asked', await friendHears(`Asked ${username} if you can teleport to them.`, from), `Friend heard ${JSON.stringify(friendHeard.slice(from))}`)
  check('/tpa reaches whoever is asked, in their language', await hear(de('Friend möchte sich zu dir teleportieren.', 'Friend wants to teleport to you.'), mine) != null, `heard ${JSON.stringify(heard.slice(mine))}`)
  from = friendHeard.length
  await command('/tpaccept', de('Anfrage von Friend angenommen.', "Accepted Friend's request."), '/tpaccept accepts in German')
  check('Friend waits out the warmup', await friendHears('Teleporting in 3s', from), `Friend heard ${JSON.stringify(friendHeard.slice(from))}`)
  check('Friend arrives beside Joiner', await friendHears(`Teleported to ${username}.`, from, 15000), `Friend heard ${JSON.stringify(friendHeard.slice(from))}`)
  await sleep(1000)
  check('Friend is where Joiner is', distance(friend.entity.position, bot.entity.position) < 2, `Friend at ${friend.entity.position}, Joiner at ${bot.entity.position}`)
  if (withXMoney) {
    const [major, minor] = String(friend.version).split('.').map(Number)
    if (major > 1 || minor >= 9) {
      check("Friend's warmup showed a boss bar", friendBars.some(([what]) => what === 'created'), `Friend's boss bars ${JSON.stringify(friendBars)}`)
      check('the boss bar went once Friend arrived', friendBars.some(([what]) => what === 'deleted'), `Friend's boss bars ${JSON.stringify(friendBars)}`)
    }
    if (!onMinestom) {
      // Joiner hits Friend: xTeleport's own tag (no combat plugin here) stops Friend teleporting.
      const target = bot.players.Friend?.entity
      check('Joiner sees Friend to hit', target != null, 'no Friend entity')
      if (target) {
        await bot.lookAt(target.position.offset(0, 1.5, 0))
        bot.attack(target)
        await sleep(500)
        from = friendHeard.length
        friend.chat('/spawn')
        check("Friend, just hit, can't teleport", await friendHears("You can't teleport while you're in combat.", from), `Friend heard ${JSON.stringify(friendHeard.slice(from))}`)
        // The tag lasts 5 seconds (the seed's combat.own-tag): over before /spawn below.
        await sleep(5500)
      }
    }
  }
  // /rtp: a search off the server thread, then the teleport.
  const before = bot.entity.position.clone()
  await command('/rtp', de('Suche einen sicheren Ort...', 'Looking for a safe spot...'), '/rtp starts a search')
  const landed = await hear(de('teleportiert', 'Teleported to'), heard.length - 1, 30000)
  check('/rtp finds a spot and teleports there', landed != null, `heard ${JSON.stringify(heard.slice(-5))}`)
  await sleep(1500)
  check('/rtp moved the player far', distance(bot.entity.position, before) > 250, `at ${bot.entity.position}, before ${before}`)
  if (withXMoney) {
    await command('/eco give Friend 10', 'Friend', '/eco gives Friend money')
    from = friendHeard.length
    friend.chat('/spawn')
    check('/spawn costs Friend 5, through xMoney', await friendHears('Paid $5.00.', from, 15000), `Friend heard ${JSON.stringify(friendHeard.slice(from))}`)
    check('Friend arrives at spawn', await friendHears('Welcome to spawn.', from, 15000), `Friend heard ${JSON.stringify(friendHeard.slice(from))}`)
    from = friendHeard.length
    friend.chat('/balance')
    check("the cost left Friend's balance", await friendHears('Balance: $5.00', from), `Friend heard ${JSON.stringify(friendHeard.slice(from))}`)
  }
  try { friend.quit() } catch {}
  finish()
}

// zChat across a network: Joiner stays on lobby, Friend moves to game, and what each says reaches
// the other through zChat on the proxy.
async function zchatNetwork () {
  const friend = mineflayer.createBot({ host: '127.0.0.1', port, username: 'Friend', auth: 'offline', version })
  const friendHeard = []
  friend.on('message', (msg) => friendHeard.push((msg.unsigned || msg).toString()))
  friend.on('error', (e) => fail(`Friend's client error: ${e.message}`, true))
  friend.on('kicked', (reason) => fail(`Friend was kicked: ${JSON.stringify(reason).slice(0, 300)}`, true))
  await new Promise((resolve) => friend.once('spawn', resolve))
  await sleep(2000)
  friend.chat('/server game')
  await sleep(5000)
  const friendHears = async (text, from, ms = 10000) => {
    for (let waited = 0; waited < ms; waited += 100) {
      if (friendHeard.slice(from).some((l) => l.includes(text))) return true
      await sleep(100)
    }
    return false
  }
  let from = friendHeard.length
  bot.chat('hello from lobby')
  check('chat from lobby reaches game', await friendHears(`[lobby] ${username}: hello from lobby`, from), `Friend heard ${JSON.stringify(friendHeard.slice(from)).slice(0, 400)}`)
  let mine = heard.length
  friend.chat('hi from game')
  check('chat from game reaches lobby', await hear('[game] Friend: hi from game', mine, 10000) != null, `heard ${JSON.stringify(heard.slice(mine)).slice(0, 400)}`)
  from = friendHeard.length
  await command('/msg Friend psst across', 'You → Friend: psst across', '/msg to a player on another server')
  check('the private message reaches the other server', await friendHears(`${username} → You: psst across`, from), `Friend heard ${JSON.stringify(friendHeard.slice(from)).slice(0, 400)}`)
  mine = heard.length
  friend.chat('/r got it')
  check('/reply answers across servers', await hear('Friend → You: got it', mine, 10000) != null, `heard ${JSON.stringify(heard.slice(mine)).slice(0, 400)}`)
  try { friend.quit() } catch {}
  finish()
}

// A second player for xBans' checks, who can be kicked and come back: their lines, whether and why
// they were kicked, whether the server let them in at all (loggedIn: past the login, into the
// game), and a way to wait for either.
function friendBot (opts = {}) {
  const friend = mineflayer.createBot({ host: '127.0.0.1', port, username: opts.name ?? 'Friend', auth: 'offline', version: opts.version ?? version })
  const state = { bot: friend, heard: [], kicked: null, loggedIn: false, spawned: false, ended: false }
  friend.on('message', (msg) => state.heard.push((msg.unsigned || msg).toString()))
  friend.on('kicked', (reason) => { state.kicked = typeof reason === 'string' ? reason : JSON.stringify(reason) })
  friend.on('error', () => {})
  friend.once('login', () => { state.loggedIn = true })
  friend.once('spawn', () => { state.spawned = true })
  friend.on('end', () => { state.ended = true })
  state.until = async (test, ms = 15000) => {
    for (let waited = 0; waited < ms; waited += 100) {
      if (test()) return true
      await sleep(100)
    }
    return false
  }
  state.hears = (text, from, ms = 10000) => state.until(() => state.heard.slice(from).some((l) => l.includes(text)), ms)
  return state
}

// xBans as staff use it on one server: Joiner (an operator, in German) punishes Friend.
async function xbans () {
  let friend = friendBot({ version: false })
  check('Friend joins', await friend.until(() => friend.spawned), 'Friend never spawned')
  await sleep(1500)
  // A tempban kicks them, with the ban screen, and keeps them out until it ends.
  bot.chat('/tempban Friend 15s testing expiry')
  check('a tempban kicks Friend with the ban screen', await friend.until(() => friend.kicked != null) && /banned/i.test(friend.kicked), `kicked: ${friend.kicked}`)
  await sleep(1000)
  friend = friendBot({ version: false })
  // Kept out at the door, during the login: a ban that only kicks once they're in the game races
  // the client's first packets, and the ban screen can be lost with the connection.
  check('the tempban keeps Friend out', await friend.until(() => friend.kicked != null || friend.ended) && !friend.loggedIn && /banned/i.test(friend.kicked || ''), `logged in ${friend.loggedIn}, spawned ${friend.spawned}, kicked: ${friend.kicked}`)
  await sleep(15000)
  friend = friendBot({ version: false })
  check('once it ends, Friend joins again', await friend.until(() => friend.spawned), `kicked: ${friend.kicked}`)
  await sleep(1500)
  // A mute stops their chat (and zChat's /msg) until it's lifted. Its reason is typed with a
  // colour code, which Joiner (an operator, but without xbans.reason.color) can't keep (#397).
  await command('/mute Friend 1h &cspam test', 'Friend', 'Joiner mutes Friend (the broadcast, in German)')
  await sleep(500)
  let mine = heard.length
  let from = friend.heard.length
  friend.bot.chat('can anyone hear me')
  check('a muted player is told so', await friend.hears("You're muted", from), `Friend heard ${JSON.stringify(friend.heard.slice(from))}`)
  const told = friend.heard.slice(from).find((l) => l.includes("You're muted")) || ''
  check("the mute's reason is saved without its colour code", told.endsWith(': spam test'), `Friend heard ${JSON.stringify(told)}`)
  check('nobody hears a muted player', (await hear('can anyone hear me', mine, 2000)) == null, `heard ${JSON.stringify(heard.slice(mine))}`)
  if (withZChat) {
    from = friend.heard.length
    friend.bot.chat(`/msg ${username} psst`)
    check("zChat's /msg is refused to a muted player", await friend.hears('muted', from), `Friend heard ${JSON.stringify(friend.heard.slice(from))}`)
    check("zChat delivers nothing", (await hear('psst', mine, 2000)) == null, `heard ${JSON.stringify(heard.slice(mine))}`)
  }
  bot.chat('/unmute Friend')
  await sleep(1500)
  mine = heard.length
  friend.bot.chat('free at last')
  check('an unmuted player is heard again', (await hear('free at last', mine, 8000)) != null, `heard ${JSON.stringify(heard.slice(mine))}`)
  // /punish (#413): the menu does exactly what the command does, so its broadcast is the command's.
  await xbansPunish()
  // /report and /reports (#395): Friend reports Joiner, Joiner (staff) hears it and closes it.
  await xbansReports(friend)
  // A reply in Joiner's language: from the console's side of /history, the chat list (a filter
  // after the name), since /history <player> alone opens the menu for a player.
  await command('/history Friend mutes', de('Verlauf', 'history'), "a lookup answers in the client's language (German)")
  bot.chat('/kick Friend bye for now')
  check('a kick takes Friend off with the kick screen', await friend.until(() => friend.kicked != null) && /kicked/i.test(friend.kicked), `kicked: ${friend.kicked}`)
  finish()
}

// xBans' /punish menu (#413), on the core's menu flows: Joiner (an operator, in German) warns Friend
// with the language template by command, then again through the menu (the template, then who's
// told, then the confirm); the two broadcasts are the same line. Where there are no menus
// (Minestom), /punish names the command instead.
async function xbansPunish () {
  if (onMinestom) return command('/punish Friend', '/ban', '/punish names the command where there are no menus')
  const title = (w) => JSON.stringify(w && w.title)
  const opened = (ms = 8000) => new Promise((resolve) => {
    const timer = setTimeout(() => { bot.removeListener('windowOpen', on); resolve(null) }, ms)
    const on = (w) => { clearTimeout(timer); resolve(w) }
    bot.once('windowOpen', on)
  })
  const click = async (slot) => {
    try { await bot.clickWindow(slot, 0, 0) } catch (e) { /* the server's answer decides */ }
  }
  const named = (w, slot) => JSON.stringify(w && w.slots[slot] && (w.slots[slot].customName || w.slots[slot].displayName || w.slots[slot].name))
  const warned = de('verwarnt', 'warned')
  let from = heard.length
  bot.chat('/warn Friend language')
  const byCommand = await hear(warned, from)
  check('/warn Friend language warns Friend', byCommand != null, `heard ${JSON.stringify(heard.slice(from))}`)
  await sleep(500)
  let next = opened()
  bot.chat('/punish Friend')
  let w = await next
  check('/punish Friend opens "what for" (in German)', w != null && title(w).includes(de('Wofür', 'What for')), `window ${title(w)}`)
  if (!w) return
  const head = w.slots[9]
  check("its first choice is Friend's head, with their record", head != null && /head|skull/.test(head.name), `slot 9 ${head && head.name}`)
  // The record, History and Alts, then the templates in config order: hacking, spam, language.
  const language = [12, 13, 14, 15].find((slot) => named(w, slot).includes('language'))
  check('the templates are listed', language != null, `slots ${[12, 13, 14, 15].map((slot) => named(w, slot)).join(', ')}`)
  if (language == null) return
  next = opened()
  await click(language)
  w = await next
  check('the template asks who is told', w != null && title(w).includes(de('Wer es erfährt', "Who's told")), `window ${title(w)}`)
  if (!w) return
  next = opened()
  await click(9)
  w = await next
  check('then the confirm, titled for Friend', w != null && title(w).includes('Friend'), `window ${title(w)}`)
  if (!w) return
  from = heard.length
  await click(49)
  const byMenu = await hear(warned, from)
  check("the menu's confirm warns Friend, announced as the command's was", byMenu != null && byMenu === byCommand, `command: ${JSON.stringify(byCommand)}, menu: ${JSON.stringify(byMenu)}`)
}

// xBans' reports (#395): Friend reports Joiner with a reason; Joiner, staff, hears the alert in
// German, then closes it from /reports' menu (the report, Close, the first note, the confirm). Where
// there are no menus (Minestom), /reports is the chat list.
async function xbansReports (friend) {
  let from = heard.length
  friend.bot.chat(`/report ${username} testing reports`)
  check('staff hear a new report', await hear(de('gemeldet', 'reported'), from) != null, `heard ${JSON.stringify(heard.slice(from))}`)
  await sleep(500)
  if (onMinestom) return command('/reports', de('Offene Meldungen', 'Open reports'), '/reports lists the open reports in chat')
  const title = (w) => JSON.stringify(w && w.title)
  const opened = (ms = 8000) => new Promise((resolve) => {
    const timer = setTimeout(() => { bot.removeListener('windowOpen', on); resolve(null) }, ms)
    const on = (w) => { clearTimeout(timer); resolve(w) }
    bot.once('windowOpen', on)
  })
  const click = async (slot) => {
    try { await bot.clickWindow(slot, 0, 0) } catch (e) { /* the server's answer decides */ }
  }
  let next = opened()
  bot.chat('/reports')
  let w = await next
  check('/reports opens the open reports', w != null && title(w).includes(de('Meldungen', 'Reports')), `window ${title(w)}`)
  if (!w) return
  next = opened()
  await click(9)
  w = await next
  check('a report says what can be done with it', w != null && title(w).includes('#'), `window ${title(w)}`)
  if (!w) return
  // Teleport, Claim, Close, Punish.
  next = opened()
  await click(11)
  w = await next
  check('closing asks a note', w != null && title(w).includes(de('Notiz', 'Note')), `window ${title(w)}`)
  if (!w) return
  next = opened()
  await click(9)
  w = await next
  check('then the confirm', w != null && title(w).includes('#'), `window ${title(w)}`)
  if (!w) return
  from = heard.length
  await click(49)
  check('the confirm closes the report', await hear(de('geschlossen', 'closed'), from) != null, `heard ${JSON.stringify(heard.slice(from))}`)
}

// xBans across a network: Joiner on lobby, Friend on game, through the proxy. The proxy's own
// punishment commands are off in this test, so Joiner's reach lobby.
async function xbansNetwork () {
  let friend = friendBot()
  check('Friend joins through the proxy', await friend.until(() => friend.spawned), `kicked: ${friend.kicked}`)
  await sleep(2000)
  friend.bot.chat('/server game')
  await sleep(5000)
  bot.chat('/mute Friend 1h muted on lobby')
  // Network mode: game hears of it from the database within its check, a second here.
  await sleep(4000)
  const from = friend.heard.length
  friend.bot.chat('hello from game')
  check('a mute made on lobby stops chat on game', await friend.hears("You're muted", from), `Friend heard ${JSON.stringify(friend.heard.slice(from))}`)
  bot.chat('/ban Friend banned on lobby')
  check('a ban made on lobby takes Friend off the network', await friend.until(() => friend.kicked != null || friend.ended, 20000), `Friend is still on: ${JSON.stringify(friend.heard.slice(-3))}`)
  check('with the ban screen', /banned/i.test(friend.kicked || ''), `kicked: ${friend.kicked}`)
  await sleep(1000)
  friend = friendBot()
  check('the proxy turns Friend away at the door', await friend.until(() => friend.kicked != null || friend.ended) && !friend.spawned && /banned/i.test(friend.kicked || ''), `spawned ${friend.spawned}, kicked: ${friend.kicked}`)
  bot.chat('/unban Friend')
  await sleep(4000)
  friend = friendBot()
  check('once unbanned, Friend gets back on', await friend.until(() => friend.spawned), `kicked: ${friend.kicked}`)
  try { friend.bot.quit() } catch {}
  finish()
}

// xVanish with zChat and xTeleport: Joiner (an operator, so xvanish.vanish and xvanish.see, in
// German) vanishes; Friend (not one) mustn't find them anywhere.
async function xvanish () {
  let friend = friendBot({ version: false })
  check('Friend joins', await friend.until(() => friend.spawned), 'Friend never spawned')
  await sleep(2000)
  // No mobs to make noise (or kill Friend) while it listens for zChat's ping. Minestom's test
  // server has no /difficulty, nor mobs.
  if (!onMinestom) bot.chat('/difficulty peaceful')
  let joinerSounds = 0
  // zChat's ping is the experience orb's sound; others (a hurt mob) don't count.
  const ping = (name) => /orb/.test(String(name?.name ?? name))
  bot.on('soundEffectHeard', (name) => { if (ping(name)) joinerSounds++ })
  bot.on('hardcodedSoundEffectHeard', (id) => { if (ping(bot.registry?.sounds?.[id]?.name ?? id)) joinerSounds++ })
  const listed = (f) => Object.keys(f.bot.players).includes(username)
  const inWorld = (f) => Object.values(f.bot.entities).some((e) => e.type === 'player' && e.username === username)
  check('Friend sees Joiner before', listed(friend) && inWorld(friend), `listed ${listed(friend)}, in the world ${inWorld(friend)}`)
  // xVanish's boss bar (Minecraft 1.9 on), drawn as the config's while-vanished.boss-bar-* say:
  // purple, one bar, full, by default.
  const bossBars = bot.registry.version['>=']('1.9')
  let bossBar = null
  bot.on('bossBarCreated', (b) => { bossBar = b })
  bot.on('bossBarDeleted', (b) => { if (bossBar?.entityUUID === b.entityUUID) bossBar = null })
  let from = friend.heard.length
  await command('/vanish', de('Du bist unsichtbar.', "You're vanished."), '/vanish answers in German')
  if (bossBars) {
    for (let i = 0; i < 50 && bossBar == null; i++) await sleep(100)
    check('a vanished player gets a boss bar', bossBar != null, 'none came')
    const look = bossBar && { title: String(bossBar.title), color: bossBar.color, dividers: bossBar.dividers, health: bossBar.health }
    check("it's in their language, purple, one bar and full (the config's defaults)",
      look?.title === de('Du bist unsichtbar', 'You are vanished') && look.color === 'purple' && look.dividers === 0 && Math.abs(look.health - 1) < 0.001,
      JSON.stringify(look))
  }
  check('Friend hears a fake quit', await friend.hears(`${username} left the game`, from), `Friend heard ${JSON.stringify(friend.heard.slice(from))}`)
  check('Joiner is gone from Friend\'s tab list', await friend.until(() => !listed(friend), 5000), 'still listed')
  check('and from Friend\'s world', await friend.until(() => !inWorld(friend), 5000), 'still in the world')
  // xTeleport: /tpa as if Joiner weren't there.
  from = friend.heard.length
  friend.bot.chat(`/tpa ${username}`)
  check("xTeleport's /tpa can't find a vanished player", await friend.hears(`No player called ${username} is online.`, from), `Friend heard ${JSON.stringify(friend.heard.slice(from))}`)
  // zChat: a mention isn't highlighted and pings no one; /msg finds no one.
  await sleep(3500)
  let mine = heard.length
  const sounds = joinerSounds
  friend.bot.chat(`hey ${username.toLowerCase()} look`)
  check('a mention of a vanished player isn\'t highlighted', await hear(`Friend: hey ${username.toLowerCase()} look`, mine) != null, `heard ${JSON.stringify(heard.slice(mine))}`)
  await sleep(1500)
  check('and pings no one', joinerSounds === sounds, `${joinerSounds - sounds} sounds`)
  from = friend.heard.length
  mine = heard.length
  friend.bot.chat(`/msg ${username} psst`)
  check("zChat's /msg can't reach a vanished player", (await hear('psst', mine, 3000)) == null, `heard ${JSON.stringify(heard.slice(mine))}`)
  const tpa = await (async () => { await sleep(250); return (await friend.bot.tabComplete('/tpa ', false, false, 8000)).map((m) => (typeof m === 'string' ? m : m.match)) })()
  check('nor is their name completed', !tpa.includes(username), `/tpa  completed to ${JSON.stringify(tpa)}`)
  // Friend relogs: still nothing to see.
  try { friend.bot.quit() } catch {}
  await sleep(2000)
  friend = friendBot({ version: false })
  check('Friend joins again', await friend.until(() => friend.spawned), 'Friend never spawned')
  await sleep(2000)
  check('a vanished player stays hidden from a player joining', !listed(friend) && !inWorld(friend), `listed ${listed(friend)}, in the world ${inWorld(friend)}`)
  // Visible again: a fake join, and back in the list.
  from = friend.heard.length
  await command('/vanish', de('wieder sichtbar', 'visible'), '/vanish again shows Joiner')
  check('Friend hears a fake join', await friend.hears(`${username} joined the game`, from), `Friend heard ${JSON.stringify(friend.heard.slice(from))}`)
  if (bossBars) {
    for (let i = 0; i < 50 && bossBar != null; i++) await sleep(100)
    check('the boss bar goes as they show again', bossBar == null, 'still there')
  }
  check('Joiner is back in Friend\'s tab list and world', await friend.until(() => listed(friend) && inWorld(friend), 5000), `listed ${listed(friend)}, in the world ${inWorld(friend)}`)
  // Minestom hides per viewer: staff (Joiner, with xvanish.see) still see a vanished player.
  // Sponge hides from everyone; Bukkit's and Fabric's staff are checked in their own scenarios.
  if (onMinestom) {
    const friendName = friend.bot.username
    const seesFriend = () => Object.keys(bot.players).includes(friendName) && Object.values(bot.entities).some((e) => e.type === 'player' && e.username === friendName)
    await command(`/vanish on ${friendName}`, de(`${friendName} ist jetzt unsichtbar.`, `${friendName} is vanished now.`), '/vanish on another player answers in German')
    await sleep(2000)
    check('staff still see a vanished player in the tab list and the world', seesFriend(), `listed ${Object.keys(bot.players).includes(friendName)}`)
    await command(`/vanish off ${friendName}`, de(`${friendName} ist wieder sichtbar.`, `${friendName} is visible again.`), '/vanish off another player')
  }
  try { friend.bot.quit() } catch {}
  finish()
}

// A Votifier v2 vote, as a server list sends one (NuVotifier's protocol): read the greeting's
// challenge, send the signed JSON, read the reply. Resolves to null once accepted, or the error.
function sendVote (username, service) {
  const net = require('net')
  const crypto = require('crypto')
  return new Promise((resolve) => {
    const socket = net.connect(votePort, '127.0.0.1')
    let buffer = ''
    let sent = false
    const done = (result) => { socket.destroy(); resolve(result) }
    socket.setTimeout(10000, () => done('the receiver timed out'))
    socket.on('error', (e) => done(`couldn't reach the receiver: ${e.message}`))
    socket.on('data', (data) => {
      buffer += data.toString('utf8')
      if (!sent && buffer.includes('\n')) {
        const greeting = buffer.slice(0, buffer.indexOf('\n')).trim().split(' ')
        buffer = buffer.slice(buffer.indexOf('\n') + 1)
        if (greeting.length !== 3 || greeting[0] !== 'VOTIFIER') return done(`not Votifier's greeting: ${greeting.join(' ')}`)
        const payload = JSON.stringify({ serviceName: service, username, address: '127.0.0.1', timestamp: String(Date.now()), challenge: greeting[2] })
        const signature = crypto.createHmac('sha256', voteToken).update(payload).digest('base64')
        const message = Buffer.from(JSON.stringify({ payload, signature }), 'utf8')
        const header = Buffer.alloc(4)
        header.writeUInt16BE(0x733a, 0)
        header.writeUInt16BE(message.length, 2)
        socket.write(Buffer.concat([header, message]))
        sent = true
      }
      if (sent && buffer.includes('\n')) {
        const reply = JSON.parse(buffer.slice(0, buffer.indexOf('\n')))
        done(reply.status === 'ok' ? null : reply.error || 'refused')
      }
    })
  })
}

async function vote (username, service, name) {
  const refused = await sendVote(username, service)
  check(name, refused == null, refused)
}

// xVote on one server: real votes through its receiver, rewards where the player is.
async function xvote () {
  // Friend has never joined: the vote waits for the name, and is paid as Friend first joins.
  await vote('Friend', 'PlanetMinecraft.com', 'a vote for a name that never joined is taken')
  await sleep(1000)
  const friend = friendBot({ version: false })
  check('Friend joins', await friend.until(() => friend.spawned), 'Friend never spawned')
  check("Friend's waiting vote is paid as Friend joins", await friend.hears('Thanks for voting', 0, 15000), `Friend heard ${JSON.stringify(friend.heard).slice(0, 400)}`)
  try { friend.bot.quit() } catch {}
  const from = heard.length
  await vote(username, 'PlanetMinecraft.com', 'a vote for a player online is taken')
  check("Joiner's vote is paid at once", await hear('Thanks for voting', from, 10000) != null, `heard ${JSON.stringify(heard.slice(from)).slice(0, 400)}`)
  if (onMinestom) {
    // Minestom has no /give: the reward's diamond goes straight into the inventory.
    const diamond = () => bot.inventory.items().some((i) => i.name === 'diamond')
    for (let i = 0; i < 50 && !diamond(); i++) await sleep(100)
    check("the vote's diamond is in Joiner's inventory", diamond(), `items ${JSON.stringify(bot.inventory.items().map((i) => i.name))}`)
  }
  await command('/vote', de('Stimme für den Server ab', 'Vote for the server'), '/vote answers in German')
  if (withXMoney) await command('/balance', '25', "the vote's money reward, paid through xMoney")
  finish()
}

// xVote across a network: the proxy receives, the server the player is on pays.
async function xvoteNetwork () {
  await vote('Friend', 'PlanetMinecraft.com', 'the proxy takes a vote for a name that never joined')
  await sleep(3000)
  const friend = friendBot()
  check('Friend joins through the proxy', await friend.until(() => friend.spawned), `kicked: ${friend.kicked}`)
  check('the waiting vote is paid on lobby, where Friend first joins', await friend.hears('Thanks for voting', 0, 20000), `Friend heard ${JSON.stringify(friend.heard).slice(0, 400)}`)
  await sleep(1000)
  friend.bot.chat('/server game')
  await sleep(5000)
  const at = friend.heard.length
  await vote('Friend', 'Minecraft-MP.com', 'the proxy takes a vote for Friend, now on game')
  check('the vote is paid on game, where Friend is', await friend.hears('Thanks for voting', at, 20000), `Friend heard ${JSON.stringify(friend.heard.slice(at)).slice(0, 400)}`)
  const from = heard.length
  await vote(username, 'PlanetMinecraft.com', 'the proxy takes a vote for Joiner, on lobby')
  check('it is paid on lobby', await hear('Thanks for voting', from, 20000) != null, `heard ${JSON.stringify(heard.slice(from)).slice(0, 400)}`)
  try { friend.bot.quit() } catch {}
  finish()
}

// xVanish across a network: Joiner on lobby, Friend (not an operator) and Watcher (one) on game,
// through the proxy. Network mode shares who's vanished through the database.
async function xvanishNetwork () {
  // One login per address every 3 s gets through Velocity (its login-ratelimit).
  const friend = friendBot()
  // A real client empties its world on a respawn, as BungeeCord's switch sends; mineflayer only on
  // a login, so Friend would keep the players it saw on lobby.
  friend.bot._client.on('respawn', () => {
    for (const [id, e] of Object.entries(friend.bot.entities)) if (e !== friend.bot.entity) delete friend.bot.entities[id]
  })
  check('Friend joins through the proxy', await friend.until(() => friend.spawned), `kicked: ${friend.kicked}`)
  await sleep(3500)
  const watcher = friendBot({ name: 'Watcher' })
  check('Watcher joins through the proxy', await watcher.until(() => watcher.spawned), `kicked: ${watcher.kicked}`)
  await sleep(2000)
  friend.bot.chat('/server game')
  watcher.bot.chat('/server game')
  await sleep(5000)
  await command('/vanish', 'Du bist unsichtbar.', '/vanish on lobby answers in German')
  // Network mode: game hears of it from the database within its check, a second here.
  await sleep(4000)
  let from = watcher.heard.length
  watcher.bot.chat('/vanish list')
  check("/vanish list on game names Joiner, vanished on lobby", await watcher.hears(`${username} not on this server`, from), `Watcher heard ${JSON.stringify(watcher.heard.slice(from))}`)
  const listed = (f) => Object.keys(f.bot.players).includes(username)
  const inWorld = (f) => Object.values(f.bot.entities).some((e) => e.type === 'player' && e.username === username)
  from = friend.heard.length
  const mine = heard.length
  bot.chat('/server game')
  // Before 1.12 the server reads a client's language only as it joins (DECISIONS.md, "A real client"),
  // and through BungeeCord the client joins game in English.
  const [major, minor] = (bot.version || '1.8').split('.').map(Number)
  const arrived = major > 1 || minor >= 12 ? 'unsichtbar beigetreten' : 'joined vanished'
  check('Joiner arrives on game vanished', await hear(arrived, mine, 15000) != null, `heard ${JSON.stringify(heard.slice(mine)).slice(0, 400)}`)
  await sleep(3000)
  check('Friend on game has no Joiner in the tab list or the world', !listed(friend) && !inWorld(friend), `listed ${listed(friend)}, in the world ${inWorld(friend)}`)
  check('nor heard them join', !friend.heard.slice(from).some((l) => l.includes(`${username} joined`)), `Friend heard ${JSON.stringify(friend.heard.slice(from))}`)
  check('Watcher, an operator, sees them', listed(watcher), 'not in Watcher\'s tab list')
  from = watcher.heard.length
  watcher.bot.chat('/vanish list')
  check('/vanish list on game now has Joiner here', await watcher.hears(`${username} level`, from), `Watcher heard ${JSON.stringify(watcher.heard.slice(from))}`)
  from = friend.heard.length
  await command('/vanish', 'wieder sichtbar', '/vanish on game shows Joiner')
  check('Friend hears a fake join', await friend.hears(`${username} joined the game`, from), `Friend heard ${JSON.stringify(friend.heard.slice(from))}`)
  check('and has Joiner back', await friend.until(() => listed(friend) && inWorld(friend), 5000), `listed ${listed(friend)}, in the world ${inWorld(friend)}`)
  for (const f of [friend, watcher]) try { f.bot.quit() } catch {}
  finish()
}

async function run () {
  if (forge) {
    // Looks like a frame of ours ('X', version 1), signed with nothing the network knows.
    bot._client.write('custom_payload', { channel: forge, data: Buffer.from([0x58, 1, 1, 4, 0x6b, 0x69, 0x63, 0x6b, ...Array(34).fill(0)]) })
    console.log(`sent a forged message on ${forge}`)
  }
  // The server reads the client's language as it joins (1.8.8 a moment later) and records it.
  await sleep(3000)
  if (plugin === 'xutilities') return xutilities()
  if (plugin === 'zchat') return zchat()
  if (plugin === 'zchat-network') return zchatNetwork()
  if (plugin === 'xmoney') return xmoney()
  if (plugin === 'xteleport') return xteleport()
  if (plugin === 'xbans') return xbans()
  if (plugin === 'xbackup') return xbackup()
  if (plugin === 'xbans-network') return xbansNetwork()
  if (plugin === 'xvanish') return xvanish()
  if (plugin === 'xvote') return xvote()
  if (plugin === 'xvote-network') return xvoteNetwork()
  if (plugin === 'xmarket') return xmarket()
  if (plugin === 'xmarket-death') return xmarketDeath()
  if (plugin === 'xvanish-network') return xvanishNetwork()
  if (plugin === 'xrewind') return xrewind()
  if (plugin === 'xlimits') return xlimits()
  if (plugin === 'xlimbo') return xlimbo()
  if (plugin === 'xlimbo-family') return xlimboFamily()
  if (plugin === 'xlimbo-network') return xlimboNetwork()
  if (plugin === 'xplots') return xplots()
  if (plugin === 'xstats') return xstats()
  if (plugin === 'xstats-family') return xstatsFamily()
  if (plugin === 'xstats-network') return xstatsNetwork()
  await command('/xsample', 'You have', 'a player-run command answers the player')
  // Chat through the core's chat bridge: xSample's format, drawn once and sent back to the sender too.
  await command('hello from the client', `[xSample] ${username}: hello from the client`, "chat in xSample's format")
  const pay = await completions('/pay ')
  check('tab completion of a player argument', pay.includes(username), `/pay  completed to ${JSON.stringify(pay)}`)
  const sub = await completions('/xsample ')
  check('tab completion of subcommands', ['give', 'reload', 'debug'].every((s) => sub.includes(s)), `/xsample  completed to ${JSON.stringify(sub)}`)
  // Brigadier's tree, built by the core (Fabric, and Paper from 1.20.6): /pay's argument by its
  // name, where a Bukkit command is one <args>. Not on Sponge or Minestom, whose command APIs
  // build their own, nor before 1.13, which sends no tree.
  if (!onSponge && !onMinestom && commandTree) {
    const args = argumentNames('pay')
    check("the client's command tree names /pay's argument", args?.includes('player'), `/pay's arguments in the tree: ${JSON.stringify(args)}`)
  }
  // The core's menu flows: /xsample gift's player picker, amount and confirm (chest menus on
  // Bukkit, Fabric, NeoForge and Sponge). Through a proxy (the pair tests, which pass --forge),
  // /xsample is the proxy's own, which has no menus, as on Minestom.
  if (!onMinestom && !forge) await xsampleGift()
  else await command('/xsample gift', 'There are no menus here', '/xsample gift says to use the command where there are no menus')
  // A core message, drawn in the client's language: German. xSample's Fabric sandbox ships no
  // lang/ files (core/platform-fabric/sandbox's XSampleMod), nor do its Sponge plugin
  // (XSampleSponge) and Minestom library (XSampleMinestom), so there it's English.
  await command('/xsample debug', onFabric || onSponge || onMinestom || fixedLanguage ? 'Checking xSample' : 'Prüfe', "a reply in the client's language (German)")
  // The client switches to English: the next reply follows.
  if (!fixedLanguage) {
    bot.setSettings({ locale: 'en_us' })
    await sleep(languageChange)
    await command('/xsample debug', 'Checking xSample', 'a reply in the language the client changed to (English)')
  }
  finish()
}

// xSample's gift menu, the core's menu flows (core/core-testing/sample's GiftMenu): Joiner, an
// operator in German, picks themself from the player picker's heads, 10 coins, and confirms; then
// again with an amount typed in chat, which goes to the menu and to no one's chat. The controls
// are the core's words (lang/de.yml; English on Fabric, NeoForge and Sponge, whose xSample ships
// none), the steps' titles xSample's English. 100 coins to start.
async function xsampleGift () {
  // xSample's Fabric, NeoForge and Sponge builds ship no lang/ files: English there.
  const de = (german, english) => (onFabric || onSponge || fixedLanguage ? english : german)
  const title = (w) => JSON.stringify(w && w.title)
  const opened = (ms = 8000) => new Promise((resolve) => {
    const timer = setTimeout(() => { bot.removeListener('windowOpen', on); resolve(null) }, ms)
    const on = (w) => { clearTimeout(timer); resolve(w) }
    bot.once('windowOpen', on)
  })
  const click = async (slot) => {
    try { await bot.clickWindow(slot, 0, 0) } catch (e) { /* the server's answer decides */ }
  }
  const named = (w, slot) => JSON.stringify(w && w.slots[slot] && (w.slots[slot].customName || w.slots[slot].displayName || w.slots[slot].name))
  let next = opened()
  bot.chat('/xsample gift')
  let w = await next
  check('/xsample gift opens the player picker', w != null && title(w).includes('Who gets them'), `window ${title(w)}`)
  if (!w) return
  const head = w.slots[9]
  check("the picker shows Joiner's head", head != null && /head|skull/.test(head.name), `slot 9 ${head && head.name}`)
  check('the controls are in German', named(w, 8).includes(de('Abbrechen', 'Cancel')), `cancel ${named(w, 8)}`)
  next = opened()
  await click(9)
  w = await next
  check('picking a player opens the amounts', w != null && title(w).includes('How many'), `window ${title(w)}`)
  if (!w) return
  next = opened()
  await click(9)
  w = await next
  check('picking an amount opens the confirm', w != null && title(w).includes(`Gift for ${username}`), `window ${title(w)}`)
  if (!w) return
  let from = heard.length
  await click(49)
  check('confirming gives, as /xsample give does', await hear(de(`${username} hat 10 Münzen bekommen`, `Gave ${username} 10 coins`), from) != null, `heard ${JSON.stringify(heard.slice(from))}`)
  await sleep(500)
  // An amount typed in chat: kept out of chat, and read by the menu.
  next = opened()
  bot.chat('/xsample gift')
  w = await next
  if (!w) return check('/xsample gift opens again', false, 'no window')
  next = opened()
  await click(9)
  w = await next
  if (!w) return check('the amounts open again', false, 'no window')
  from = heard.length
  await click(49)
  check('"type one" asks in chat, in German', await hear(de('Tippe, wie viele Münzen', 'Type how many coins'), from) != null, `heard ${JSON.stringify(heard.slice(from))}`)
  next = opened()
  bot.chat('25')
  w = await next
  check('the typed amount opens the confirm', w != null && title(w).includes(`Gift for ${username}`), `window ${title(w)}`)
  check('the typed amount went to no one\'s chat', !heard.slice(from).some((l) => l.includes(`${username}: 25`)), `heard ${JSON.stringify(heard.slice(from))}`)
  if (!w) return
  from = heard.length
  await click(49)
  check('confirming the typed amount gives it', await hear(de(`${username} hat 25 Münzen bekommen`, `Gave ${username} 25 coins`), from) != null, `heard ${JSON.stringify(heard.slice(from))}`)
  await command('/xsample', 'You have 135 coins', 'the two gifts are in the balance')
}

// xMarket as a player uses it, through its menus: Joiner (an operator, in German) is given money
// through xMoney, opens /shop, clicks into the ores, picks the diamond, and buys one on the amount
// screen; then sells it with /sell hand, buys stone with /shop buy, and asks /worth. Every click
// in a menu is cancelled by the server, which sends the client the truth back, so what Joiner ends
// up holding is only what xMarket gave after payment.
async function xmarket () {
  const title = (w) => JSON.stringify(w && w.title)
  const opened = (ms = 8000) => new Promise((resolve) => {
    const timer = setTimeout(() => { bot.removeListener('windowOpen', on); resolve(null) }, ms)
    const on = (w) => { clearTimeout(timer); resolve(w) }
    bot.once('windowOpen', on)
  })
  const click = async (slot) => {
    try { await bot.clickWindow(slot, 0, 0) } catch (e) { /* a refused click is the point */ }
  }
  const count = (name) => bot.inventory.items().filter((i) => i.name === name).reduce((n, i) => n + i.count, 0)
  if (withXMoney) await command(`/eco give ${username} 1000`, username, '/eco gives the client money through xMoney')
  let w = opened()
  bot.chat('/shop')
  w = await w
  check('/shop opens its menu of categories', w != null && title(w).includes('Shop'), `window ${title(w)}`)
  if (!w) return finish()
  // The ores sit at slot 14 (shops/ores.yml).
  let next = opened()
  await click(14)
  w = await next
  check('a category opens from its icon', w != null && title(w).includes('Ores'), `window ${title(w)}`)
  if (!w) return finish()
  const slot = w.slots.findIndex((s, i) => i < 45 && s && s.name === 'diamond')
  check('the category shows the diamond', slot >= 0, `slots ${JSON.stringify(w.slots.slice(0, 45).filter(Boolean).map((s) => s.name)).slice(0, 300)}`)
  if (slot < 0) return finish()
  next = opened()
  await click(slot)
  w = await next
  check('the amount screen opens, in German', w != null && title(w).includes(de('kaufen', 'Buy')), `window ${title(w)}`)
  if (!w) return finish()
  const from = heard.length
  await click(40)
  check('buying on the amount screen pays and gives', await hear(de('Gekauft: 1× Diamond für $200.00', 'Bought 1× Diamond for $200.00'), from) != null, `heard ${JSON.stringify(heard.slice(from))}`)
  await sleep(1000)
  check('the client holds the one diamond bought, no more', count('diamond') === 1, `holds ${count('diamond')}`)
  if (bot.currentWindow) bot.closeWindow(bot.currentWindow)
  await sleep(500)
  // It went to the hotbar's first free slot, the one held.
  bot.setQuickBarSlot(bot.inventory.items().find((i) => i.name === 'diamond').slot - 36)
  await sleep(500)
  await command('/sell hand', de('Verkauft: 1× Diamond für $60.00.', 'Sold 1× Diamond for $60.00.'), '/sell hand takes the diamond and pays')
  await sleep(500)
  check('the diamond is gone', count('diamond') === 0, `holds ${count('diamond')}`)
  await command('/shop buy stone 64', de('Gekauft: 64× Stone für $64.00.', 'Bought 64× Stone for $64.00.'), '/shop buy buys without the menu')
  await sleep(500)
  bot.setQuickBarSlot(bot.inventory.items().find((i) => i.name === 'stone').slot - 36)
  await sleep(500)
  await command('/worth', de('Stone verkauft sich für $0.30 pro Stück, $19.20 für 64.', 'Stone sells for $0.30 each, $19.20 for 64.'), '/worth prices the held stack')
  if (withXMoney) await command('/balance', de('Kontostand: $796.00', 'Balance: $796.00'), 'xMoney took 200 and 64, and paid 60')
  finish()
}

// xMarket's /sellgui with a death while it's open (xmarket-death, with --xmoney): a diamond, which
// has a price, and a bedrock, which hasn't, put in its chest, then Joiner dies with it open. Nothing
// may be lost or come twice: the diamond is sold (xMoney pays $60), the bedrock drops once with the
// rest of what Joiner carried, the chest keeps nothing, and the respawned Joiner has nothing back.
async function xmarketDeath () {
  const title = (w) => JSON.stringify(w && w.title)
  const count = (name) => bot.inventory.items().filter((i) => i.name === name).reduce((n, i) => n + i.count, 0)
  const opened = (ms = 8000) => new Promise((resolve) => {
    const timer = setTimeout(() => { bot.removeListener('windowOpen', on); resolve(null) }, ms)
    const on = (w) => { clearTimeout(timer); resolve(w) }
    bot.once('windowOpen', on)
  })
  // How many dropped item entities of [item] the server has, as a scoreboard reads it back.
  const dropped = async (item) => {
    bot.chat(`/execute store result score #${item} xmarket_drops if entity @e[type=minecraft:item,nbt={Item:{id:"minecraft:${item}"}}]`)
    await sleep(500)
    const from = heard.length
    bot.chat(`/scoreboard players get #${item} xmarket_drops`)
    const line = await hear(`#${item}`, from)
    const m = line && line.match(/(\d+)\s*\[/)
    return m ? Number(m[1]) : null
  }
  // Joiner's balance through xMoney, as /balance says it: an earlier scenario may have spent some.
  const balance = async () => {
    const from = heard.length
    bot.chat('/balance')
    const line = await hear(de('Kontostand', 'Balance'), from)
    const m = line && line.match(/\$([\d,]+\.\d\d)/)
    return m ? Number(m[1].replace(/,/g, '')) : null
  }
  await command('/gamerule keepInventory false', '', 'the world drops what a player carries at death')
  await command('/scoreboard objectives add xmarket_drops dummy', '', 'a scoreboard to count the drops')
  const before = withXMoney ? await balance() : null
  bot.chat(`/give ${username} minecraft:diamond 1`)
  bot.chat(`/give ${username} minecraft:bedrock 1`)
  await sleep(1500)
  check('the client holds a diamond and a bedrock', count('diamond') === 1 && count('bedrock') === 1, `holds ${count('diamond')} diamond, ${count('bedrock')} bedrock`)
  let w = opened()
  bot.chat('/sellgui')
  w = await w
  check('/sellgui opens its chest', w != null, `window ${title(w)}`)
  if (!w) return finish()
  // Shift-clicks from the client's own slots (after the chest's) move each into the chest.
  for (const name of ['diamond', 'bedrock']) {
    const slot = w.slots.findIndex((s, i) => i >= w.inventoryStart && s && s.name === name)
    try { await bot.clickWindow(slot, 0, 1) } catch (e) { /* the server's answer decides */ }
    await sleep(500)
  }
  const inChest = (name) => w.slots.filter((s, i) => i < w.inventoryStart && s && s.name === name).length
  check('both are in the chest', inChest('diamond') === 1 && inChest('bedrock') === 1, `chest ${JSON.stringify(w.slots.slice(0, w.inventoryStart).filter(Boolean).map((s) => s.name))}`)
  const died = new Promise((resolve) => bot.once('death', resolve))
  bot.chat('/kill')
  await Promise.race([died, sleep(8000)])
  await new Promise((resolve) => bot.once('spawn', resolve)).catch(() => {})
  await sleep(2000)
  check('the respawned client has nothing back', count('diamond') === 0 && count('bedrock') === 0, `holds ${count('diamond')} diamond, ${count('bedrock')} bedrock`)
  const bedrock = await dropped('bedrock')
  check('the bedrock dropped once where the client died', bedrock === 1, `${bedrock} bedrock items on the ground`)
  const diamond = await dropped('diamond')
  check('the diamond was sold, not dropped', diamond === 0, `${diamond} diamond items on the ground`)
  if (withXMoney) {
    const after = await balance()
    check("xMoney paid the diamond's $60, once", before != null && after != null && Math.abs(after - before - 60) < 0.001, `balance ${before} before, ${after} after`)
  }
  finish()
}

// xBackup as an operator uses it in game: Joiner (in German) changes a block, backs up, then plans,
// stages and calls off a restore of the world; replies from xBackup's lang/de.yml. Friend, who
// isn't an operator, can't back up.
async function xbackup () {
  const at = bot.entity.position.floored()
  // Beside Joiner, not under them.
  const block = `${at.x + 2} ${at.y + 1} ${at.z + 2}`
  bot.chat(`/setblock ${block} minecraft:gold_block`)
  await sleep(1000)
  await command('/backup now from the client', de('Gesichert', 'Backed up'), '/backup now backs up, answering in German')
  const sub = await completions('/backup ')
  check('tab completion of /backup', ['now', 'list', 'status', 'restore'].every((s) => sub.includes(s)), `/backup  completed to ${JSON.stringify(sub)}`)
  await command('/backup list', 'from the client', '/backup list shows the backup and its reason')
  bot.chat(`/setblock ${block} minecraft:air`)
  await sleep(1000)
  await command('/backup restore latest world', de('würde', 'would change'), 'a restore is planned first, in German')
  await command('/backup restore latest world confirm', de('Vorbereitet', 'Staged'), 'confirmed, it is staged for the next start')
  await command('/backup status', de('Wiederherstellung wartet', 'Restore waiting'), '/backup status says a restore is waiting')
  await command('/backup restore cancel', de('Abgebrochen', 'Cancelled'), 'the restore is called off')
  const friend = friendBot({ version: false })
  check('Friend joins', await friend.until(() => friend.spawned), 'Friend never spawned')
  await sleep(1500)
  const from = friend.heard.length
  friend.bot.chat('/backup now')
  // Where the command tree is the core's (Fabric, Paper from 1.20.6: /backup's tree has its
  // subcommands, not Bukkit's one <args>), Brigadier hides what a player may not run, so it's an
  // incorrect argument there; on Bukkit's command map, our own "no permission".
  const tree = argumentNames('backup')
  const brigadier = onFabric || (!onSponge && !onMinestom && tree != null && !tree.includes('args'))
  check("a player without xbackup.now can't back up", await friend.hears(brigadier ? 'Incorrect argument' : 'permission', from), `Friend heard ${JSON.stringify(friend.heard.slice(from))}`)
  try { friend.bot.quit() } catch {}
  finish()
}

// xRewind as staff use it: the client breaks a block and places one, both logged by the world
// hooks; a lookup shows them in German, a rollback puts the broken block back and takes the
// placed one away, and the inspector turns on and off.
async function xrewind () {
  const Vec3 = bot.entity.position.constructor
  await command(`/gamemode creative ${username}`, '', 'the client is in creative mode')
  await sleep(1000)
  const at = bot.entity.position.floored()
  const ground = at.offset(0, -1, 0)
  const broken = ground.offset(2, 1, 0)
  const placedOn = ground.offset(3, 0, 0)
  await command(`/setblock ${broken.x} ${broken.y} ${broken.z} minecraft:oak_planks`, '', 'a block to break is set')
  await command(`/setblock ${placedOn.x} ${placedOn.y} ${placedOn.z} minecraft:stone`, '', 'a block to place on is set')
  await command(`/fill ${placedOn.x} ${placedOn.y + 1} ${placedOn.z} ${placedOn.x} ${placedOn.y + 2} ${placedOn.z} minecraft:air`, '', 'room to place')
  await sleep(1000)
  const planks = bot.blockAt(broken)
  check('the block to break is there', planks && planks.name === 'oak_planks', `found ${planks && planks.name}`)
  if (!planks || planks.name !== 'oak_planks') return finish()
  try { await bot.dig(planks, true) } catch (e) { fail(`couldn't break the planks: ${e.message}`) }
  await command(`/give ${username} minecraft:glass 1`, '', 'the client gets glass')
  await sleep(1000)
  const glass = bot.inventory.items().find((i) => i.name === 'glass')
  check('the client holds glass', glass != null, `inventory ${JSON.stringify(bot.inventory.items().map((i) => i.name))}`)
  if (glass) {
    await bot.equip(glass, 'hand')
    try { await bot.placeBlock(bot.blockAt(placedOn), new Vec3(0, 1, 0)) } catch (e) { /* the place may land after the timeout */ }
  }
  await sleep(1500)
  const placed = placedOn.offset(0, 1, 0)
  check('the glass is placed', bot.blockAt(placed) && bot.blockAt(placed).name === 'glass', `found ${bot.blockAt(placed) && bot.blockAt(placed).name}`)
  await command('/xr lookup r:10 t:1h', de('zerstörte', 'broke'), 'a lookup shows the break, in German')
  check('and the place', (await hear(de('setzte', 'placed'), 0)) != null, `heard ${JSON.stringify(heard.slice(-8))}`)
  await command(`/xr rollback u:${username} t:1h r:10`, de('Zurückgesetzt', 'Rolled back'), 'the rollback runs and says so')
  await sleep(1500)
  check('the broken planks are back', bot.blockAt(broken) && bot.blockAt(broken).name === 'oak_planks', `found ${bot.blockAt(broken) && bot.blockAt(broken).name}`)
  check('the placed glass is gone', bot.blockAt(placed) && bot.blockAt(placed).name === 'air', `found ${bot.blockAt(placed) && bot.blockAt(placed).name}`)
  await command('/xr undo', de('Rückgängig gemacht', 'Undid'), 'the rollback is undone')
  await sleep(1500)
  check('the undo takes the planks away again', bot.blockAt(broken) && bot.blockAt(broken).name === 'air', `found ${bot.blockAt(broken) && bot.blockAt(broken).name}`)
  await command('/xr inspect', de('Inspektor', 'Inspector'), 'the inspector turns on')
  await command('/xr inspect', de('Inspektor', 'Inspector'), 'and off')
  finish()
}

// xLimits as a player meets it, with xlimits/bukkit's boot seed (3 cows and 1 hopper per chunk):
// Joiner, an operator (who has no xlimits.bypass), in German, reads /xlimits here, fills their
// chunk with cows, has a spawn egg refused and is told why (the world hooks name the player), then
// places a hopper and has a second refused, the block gone again. Hoppers first, so no cow
// stands where one goes.
async function xlimits () {
  const { Vec3 } = require('vec3')
  await command('/xlimits here', de('Profil', 'profile'), '/xlimits here answers in German')
  const chunkOf = (p) => `${Math.floor(p.x) >> 4},${Math.floor(p.z) >> 4}`
  const here = chunkOf(bot.entity.position)
  // Two ground blocks beside the player, in the player's own chunk, with room above: air (not a
  // flower, which a block isn't placed over) and no mob (the server refuses a block placed into an
  // entity without an event; a new world's animals stand about, seen on 1.13.2).
  const feet = bot.entity.position.floored()
  const solid = (p) => bot.blockAt(p) && bot.blockAt(p).boundingBox === 'block'
  const noMob = (p) => !Object.values(bot.entities).some((e) => e !== bot.entity && e.position &&
      Math.abs(e.position.x - (p.x + 0.5)) < 0.7 + (e.width || 1) / 2 && Math.abs(e.position.z - (p.z + 0.5)) < 0.7 + (e.width || 1) / 2 &&
      e.position.y < p.y + 1.5 && e.position.y + (e.height || 2) > p.y - 0.5)
  const free = (p) => bot.blockAt(p) && bot.blockAt(p).name === 'air' && noMob(p)
  const near = [new Vec3(1, -1, 0), new Vec3(-1, -1, 0), new Vec3(0, -1, 1), new Vec3(0, -1, -1), new Vec3(1, -1, 1), new Vec3(-1, -1, -1),
    new Vec3(2, -1, 0), new Vec3(-2, -1, 0), new Vec3(0, -1, 2), new Vec3(0, -1, -2), new Vec3(2, -1, 2), new Vec3(-2, -1, -2)]
    .map((o) => feet.plus(o)).filter((p) => chunkOf(p) === here)
  let spots = near.filter((p) => solid(p) && free(p.plus(new Vec3(0, 1, 0))))
  if (spots.length < 2) {
    // A random world's ground (grass, flowers, a slope, the chunk's edge) can leave too few: make
    // two, stone with air above, where no mob stands.
    for (const p of near.filter((q) => noMob(q.plus(new Vec3(0, 1, 0)))).slice(0, 4)) {
      bot.chat(`/setblock ${p.x} ${p.y} ${p.z} stone`)
      bot.chat(`/setblock ${p.x} ${p.y + 1} ${p.z} air`)
    }
    await sleep(1500)
    spots = near.filter((p) => solid(p) && free(p.plus(new Vec3(0, 1, 0))))
  }
  check('two ground blocks in the player\'s chunk', spots.length >= 2, `found ${spots.length}`)
  if (spots.length < 2) return finish()
  // The given item can take a moment to arrive, and the server must know the new held slot before
  // the click that uses it, or the first click lands with the old hand (seen on CI's 1.13.2 cell:
  // the first hopper never placed, the second did, so the cap was tested one block late).
  const count = (name) => bot.inventory.items().filter((i) => i.name === name).reduce((n, i) => n + i.count, 0)
  const hold = async (name) => {
    let item
    for (let waited = 0; waited < 5000 && !item; waited += 250) {
      await sleep(250)
      item = bot.inventory.items().find((i) => i.name === name)
    }
    if (!item) return false
    await bot.equip(item, 'hand')
    await sleep(750)
    return bot.heldItem != null && bot.heldItem.name === name
  }
  const placed = []
  bot.chat(`/give ${username} hopper 2`)
  check('the client holds hoppers', await hold('hopper'), 'no hoppers given')
  const above = (p) => p.plus(new Vec3(0, 1, 0))
  try { await bot.placeBlock(bot.blockAt(spots[0]), new Vec3(0, 1, 0)) } catch (e) { placed.push(`first: ${e.message}`) }
  await sleep(1000)
  check('the first hopper is placed', bot.blockAt(above(spots[0])).name === 'hopper', `there: ${bot.blockAt(above(spots[0])).name}${placed.length ? `; ${placed.join('; ')}` : ''}`)
  let from = heard.length
  try { await bot.placeBlock(bot.blockAt(spots[1]), new Vec3(0, 1, 0)) } catch (e) { /* refused */ }
  check('a hopper past the cap is refused, in German',
    await hear(de('Dieser Chunk hat 1 von 1 hopper.', 'This chunk has 1 of 1 hopper.'), from) != null, `heard ${JSON.stringify(heard.slice(from)).slice(0, 400)}`)
  await sleep(1000)
  check('the refused hopper isn\'t there', bot.blockAt(above(spots[1])).name !== 'hopper', `there: ${bot.blockAt(above(spots[1])).name}`)
  // NoAI, so none wanders into the next chunk before the egg (the player can stand at its edge),
  // which would leave the chunk under its cap and let the egg through.
  for (let i = 0; i < 3; i++) bot.chat('/summon cow ~ ~ ~ {NoAI:1b}')
  await sleep(1500)
  bot.chat(`/give ${username} cow_spawn_egg 1`)
  check('the client holds a spawn egg', await hold('cow_spawn_egg'), 'no egg given')
  // A refused egg stays in the hand, so whether it was used shows only in what's heard. A click
  // the server never took (the egg still held, nothing heard) is clicked again, once; the note
  // says which it was.
  from = heard.length
  const told = de('Dieser Chunk hat 3 von 3 cow.', 'This chunk has 3 of 3 cow.')
  const notes = []
  const egg = async () => {
    try { await bot.activateBlock(bot.blockAt(spots[2] || spots[1]), new Vec3(0, 1, 0)) } catch (e) { notes.push(e.message) }
    return hear(told, from, 5000)
  }
  let refused = await egg()
  if (refused == null && count('cow_spawn_egg') > 0) {
    notes.push('nothing heard with the egg still held: clicked again')
    refused = await egg()
  }
  check('a spawn egg past the cap is refused, and the player told why, in German', refused != null,
    `heard ${JSON.stringify(heard.slice(from)).slice(0, 400)}; ${count('cow_spawn_egg')} eggs held${notes.length ? `; ${notes.join('; ')}` : ''}`)
  finish()
}

// xLimbo as a network's fallback, on its own server: everyone who joins lands in limbo.
async function xlimbo () {
  const under = (b) => b.blockAt(b.entity.position.offset(0, -1, 0))?.name
  check('Joiner lands on the purple glass floor', under(bot) === 'purple_stained_glass' && Math.abs(bot.entity.position.y - 65) < 0.5,
    `at ${bot.entity.position}, on ${under(bot)}`)
  check('and is welcomed in German', await hear(de('Der Server ist gerade nicht erreichbar', 'The server is unavailable right now'), 0) != null, `heard ${JSON.stringify(heard)}`)
  check('in creative, flying', bot.game.gameMode === 'creative', `game mode ${bot.game.gameMode}`)
  // Paper sends the action bar as its own packet, which mineflayer reads into no event: its text,
  // a component of a few parts (Gib, /join, ein...), is read off the packet as it is.
  const bars = []
  bot.on('actionBar', (msg) => bars.push(msg.toString()))
  bot._client.on('action_bar', (packet) => bars.push(JSON.stringify(packet)))
  const hint = (b) => b.includes('/join') && b.includes(de('Gib', 'Type'))
  for (let waited = 0; waited < 6000 && !bars.some(hint); waited += 100) await sleep(100)
  check('the action bar shows the hint in German', bars.some(hint), `action bars ${JSON.stringify(bars.slice(-3)).slice(0, 300)}`)
  const friend = friendBot({ version: false })
  check('Friend joins', await friend.until(() => friend.spawned), 'Friend never spawned')
  await sleep(2500)
  const sees = Object.values(bot.entities).some((e) => e.type === 'player' && e.username === 'Friend')
  check("hide-others: Friend isn't in Joiner's world", !sees, 'Joiner sees Friend')
  await command('/xlimbo list', de('In Limbo (2)', 'In limbo (2)'), '/xlimbo list counts both, in German')
  await command('/join', de('Verbinde dich mit main', 'Connecting you to main'), "/join asks the proxy for main, in German")
  await command('/server', de('Warte', 'Wait'), "/join's alias shares its cooldown")
  try { friend.bot.quit() } catch {}
  finish()
}

// xLimbo's companion on Velocity (xlimbo/velocity/network.sh): lobby's floor is stone, the limbo's
// purple glass, so where Joiner stands says which server they're on. The boot's steps stop and
// start lobby while this runs ("backend stop", "backend start").
async function xlimboNetwork () {
  const under = () => bot.entity && bot.blockAt(bot.entity.position.offset(0, -1, 0))?.name
  const until = async (test, ms) => {
    for (let waited = 0; waited < ms; waited += 200) {
      if (test()) return true
      await sleep(200)
    }
    return test()
  }
  const from = heard.length
  check('Joiner joins lobby', await until(() => under() === 'stone', 15000), `on ${under()}`)
  // Said on lobby, which logs it: the boot stops lobby once it has (network-checks.txt), and its
  // "Server closed" kick is what the proxy turns into a move to limbo.
  bot.chat('on lobby, stop it')
  const caught = await hear(de('lobby ist ausgefallen', 'lobby went down'), from, 120000)
  check("lobby going down sends Joiner to limbo, told why in German, not off the network", caught != null, `heard ${JSON.stringify(heard.slice(from)).slice(0, 400)}`)
  check("Joiner stands on limbo's floor", await until(() => under() === 'purple_stained_glass', 20000), `on ${under()} at ${bot.entity?.position}`)
  // The boot starts lobby again: the proxy sees it answer, and the limbo's queue sends Joiner home.
  const back = await hear(de('Der Server ist wieder da', 'The server is back up'), from, 240000)
  check('Joiner is told lobby is back', back != null, `heard ${JSON.stringify(heard.slice(from)).slice(0, 400)}`)
  check('and is back on lobby', await until(() => under() === 'stone', 30000), `on ${under()} at ${bot.entity?.position}`)
  finish()
}

// xLimbo as a world on a server players play on, through xTeleport and xVanish (boot.sh --family).
async function xlimboFamily () {
  const friend = friendBot({ version: false })
  check('Friend joins', await friend.until(() => friend.spawned), 'Friend never spawned')
  await sleep(2000)
  bot.chat('/gamemode survival Friend')
  check("Friend joins in the main world, not limbo", friend.bot.game.gameMode === 'survival' || await friend.until(() => friend.bot.game.gameMode === 'survival', 3000), `Friend's game mode ${friend.bot.game.gameMode}`)
  // xTeleport's spawn, where Joiner stands: where /join takes Friend back.
  bot.chat('/setspawn')
  await sleep(1500)
  const spawn = bot.entity.position.clone()
  const distance = (a, b) => Math.sqrt((a.x - b.x) ** 2 + (a.y - b.y) ** 2 + (a.z - b.z) ** 2)
  const under = (b) => b.blockAt(b.entity.position.offset(0, -1, 0))?.name
  let from = friend.heard.length
  await command('/xlimbo send Friend', de('wurde nach Limbo geschickt', 'to limbo'), '/xlimbo send answers in German')
  check('Friend is told, in their own language', await friend.hears("You're in limbo for now", from), `Friend heard ${JSON.stringify(friend.heard.slice(from))}`)
  check("Friend stands on limbo's floor", await friend.until(() => under(friend.bot) === 'purple_stained_glass', 5000), `Friend at ${friend.bot.entity.position} on ${under(friend.bot)}`)
  check('in adventure mode, so nothing from limbo comes back with them', await friend.until(() => friend.bot.game.gameMode === 'adventure', 3000), `game mode ${friend.bot.game.gameMode}`)
  // Joiner vanishes and follows: Friend's count leaves Joiner out, Joiner's doesn't.
  await command('/vanish', de('Du bist unsichtbar.', "You're vanished."), 'Joiner vanishes')
  await command('/xlimbo send Joiner', de('wurde nach Limbo geschickt', 'to limbo'), 'Joiner sends themselves to limbo')
  await sleep(1500)
  await command('/xlimbo', de('2 in Limbo', '2 in limbo'), 'Joiner, who can see vanished players, counts both')
  from = friend.heard.length
  friend.bot.chat('/xlimbo')
  check("Friend's count leaves the vanished Joiner out", await friend.hears('1 in limbo', from), `Friend heard ${JSON.stringify(friend.heard.slice(from))}`)
  // Friend's /join: through xTeleport's spawn, their game mode given back.
  from = friend.heard.length
  friend.bot.chat('/join')
  check('Friend is sent back', await friend.hears('Connecting you to spawn', from), `Friend heard ${JSON.stringify(friend.heard.slice(from))}`)
  check("Friend arrives at xTeleport's spawn", await friend.until(() => distance(friend.bot.entity.position, spawn) < 2, 10000), `Friend at ${friend.bot.entity.position}, spawn ${spawn}`)
  check('in survival again', await friend.until(() => friend.bot.game.gameMode === 'survival', 3000), `game mode ${friend.bot.game.gameMode}`)
  await command('/join', de('Verbinde dich mit spawn', 'Connecting you to spawn'), "Joiner's /join, in German")
  await sleep(1500)
  check('Joiner is back at spawn', distance(bot.entity.position, spawn) < 2, `at ${bot.entity.position}, spawn ${spawn}`)
  await command('/vanish', de('wieder sichtbar', 'visible'), 'Joiner shows again')
  try { friend.bot.quit() } catch {}
  finish()
}

// xPlots as a player meets it: Joiner (an operator, in German) makes a field of two 5×5 plots
// beside where they stand, rents the first through its sign and menu (with --xmoney, paid through
// xMoney, xTeleport beside it), and Friend, who isn't an operator, can't break a block in it until
// Joiner adds them as a member. With --xmoney, the plot home is in xTeleport's /homes and /home.
async function xplots () {
  const opened = (ms = 8000) => new Promise((resolve) => {
    const timer = setTimeout(() => { bot.removeListener('windowOpen', on); resolve(null) }, ms)
    const on = (w) => { clearTimeout(timer); resolve(w) }
    bot.once('windowOpen', on)
  })
  const title = (w) => JSON.stringify(w && w.title)
  const at = bot.entity.position.floored()
  const g = at.y - 1
  const x0 = at.x + 3
  const z0 = at.z + 3
  // No mobs: the flat world spawns slimes, and one that kills Joiner (or Friend) respawns them
  // somewhere else, which a check of where they stand then reads as the plugin's doing.
  await command('/difficulty peaceful', 'Peaceful', 'no mobs to get in the way')
  // Flat ground of dirt under the field and the path beside it, clear air above: the world's own
  // terrain doesn't matter.
  await command(`/fill ${x0 - 2} ${g} ${z0 - 3} ${x0 + 13} ${g} ${z0 + 7} minecraft:dirt`, '', 'the ground is made')
  await command(`/fill ${x0 - 2} ${g + 1} ${z0 - 3} ${x0 + 13} ${g + 6} ${z0 + 7} minecraft:air`, '', 'the air above is cleared')
  await sleep(1000)
  // Fabric's and NeoForge's worlds are named by their dimension.
  const worldName = onFabric ? 'minecraft:overworld' : 'world'
  await command(`/xplots select ${worldName} ${x0} ${g} ${z0} ${x0 + 11} ${g + 6} ${z0 + 4}`, de('Ausgewählt', 'Selected'), '/xplots select takes the corners')
  await command('/xplots field create client size:5 path:2', '= 2', 'the field is previewed')
  await command('/xplots confirm', de('Erstellt:', 'Made'), 'the field is made, in German')
  if (withXMoney) await command(`/eco give ${username} 1000`, username, '/eco gives the client money through xMoney')
  const Vec3 = bot.entity.position.constructor
  const signAt = new Vec3(x0, g + 1, z0 + 5)
  let sign = null
  for (let waited = 0; waited < 8000 && !(sign && sign.name.includes('sign')); waited += 250) {
    await sleep(250)
    sign = bot.blockAt(signAt)
  }
  check("the plot's sign stands on the path", sign != null && sign.name.includes('sign'), `found ${sign && sign.name} at ${signAt}`)
  if (!sign || !sign.name.includes('sign')) return finish()
  // Within reach of the sign, on the path in front of it.
  await command(`/tp ${username} ${x0 + 0.5} ${g + 1} ${z0 + 7.5}`, '', 'Joiner walks up to the sign')
  await sleep(1500)
  let w = opened()
  await bot.activateBlock(sign)
  w = await w
  check('clicking a free plot\'s sign opens the rent menu, in German', w != null && title(w).includes(de('mieten', 'Rent')), `window ${title(w)}`)
  if (!w) return finish()
  const from = heard.length
  try { await bot.clickWindow(11, 0, 0) } catch (e) { /* the menu closes as it rents */ }
  check('renting from the menu pays and rents', await hear(de('Du hast', 'You rented'), from) != null, `heard ${JSON.stringify(heard.slice(from))}`)
  if (bot.currentWindow) bot.closeWindow(bot.currentWindow)
  if (withXMoney) await command('/balance', de('Kontostand: $900.00', 'Balance: $900.00'), 'xMoney took the rent')
  // Friend, no operator, beside the plot: a block in it can't be broken until they're a member.
  const target = new Vec3(x0 + 2, g + 1, z0 + 2)
  await command(`/setblock ${target.x} ${target.y} ${target.z} minecraft:dirt`, '', 'a block in the plot')
  const friend = friendBot({ version: false })
  check('Friend joins', await friend.until(() => friend.spawned), 'Friend never spawned')
  await sleep(1500)
  await command(`/tp Friend ${x0 + 2.5} ${g + 1} ${z0 - 1.5}`, '', 'Friend stands on the path beside the plot')
  await sleep(1500)
  const dig = async () => {
    const block = friend.bot.blockAt(target)
    if (block && block.name !== 'air') {
      try { await friend.bot.dig(block, true) } catch (e) { /* refused or out of reach: what's checked is the block */ }
    }
    await sleep(1500)
    const now = bot.blockAt(target)
    return now ? now.name : null
  }
  let left = await dig()
  check("Friend, not a member, can't break a block in the plot", left === 'dirt', `the block is ${left}`)
  await command('/plots add Friend', de('Hinzugefügt:', 'Added'), '/plots add makes Friend a member, in German')
  left = await dig()
  check('as a member, Friend can', left === 'air', `the block is ${left}`)
  try { friend.bot.quit() } catch {}
  // The world stops at a plot's edge (xPlots' own regions on Fabric and NeoForge, its listeners on
  // Bukkit): water poured on the path between the plots flows along the path but not into
  // either, and a piston on the path can't push a block into the free plot. Ticks, not time, are
  // waited for: water spreads a block every 5, a piston moves in 2.
  const path = x0 + 5
  await command(`/setblock ${path} ${g + 1} ${z0 + 2} minecraft:water`, '', 'water on the path')
  await bot.waitForTicks(40)
  const name = (x, y, z) => { const b = bot.blockAt(new Vec3(x, y, z)); return b ? b.name : null }
  check('water flows along the path', name(path + 1, g + 1, z0 + 2) === 'water', `beside it is ${name(path + 1, g + 1, z0 + 2)}`)
  check("water doesn't flow into a plot", name(path - 1, g + 1, z0 + 2) === 'air' && name(path + 2, g + 1, z0 + 2) === 'air',
    `the plots' edges are ${name(path - 1, g + 1, z0 + 2)} and ${name(path + 2, g + 1, z0 + 2)}`)
  await command(`/fill ${path} ${g + 1} ${z0} ${path + 1} ${g + 1} ${z0 + 4} minecraft:air`, '', 'the water is taken away')
  await command(`/setblock ${path + 2} ${g + 1} ${z0} minecraft:stone`, '', 'a block at the free plot\'s edge')
  await command(`/setblock ${path + 1} ${g + 1} ${z0} minecraft:piston[facing=east]`, '', 'a piston on the path facing it')
  await command(`/setblock ${path} ${g + 1} ${z0} minecraft:redstone_block`, '', 'the piston powered')
  await bot.waitForTicks(20)
  check("a piston on the path can't push into a plot", name(path + 2, g + 1, z0) === 'stone' && name(path + 3, g + 1, z0) === 'air',
    `the plot's edge is ${name(path + 2, g + 1, z0)}, the block behind it ${name(path + 3, g + 1, z0)}`)
  await command(`/fill ${path} ${g + 1} ${z0} ${path + 3} ${g + 1} ${z0} minecraft:air`, '', 'the piston is taken away')
  if (withXMoney) {
    await command('/homes', 'client-1', "xTeleport's /homes lists the plot home")
    // Away from the plot's front, on the ground made above: nothing of the world's own around.
    const fromFront = () => Math.hypot(bot.entity.position.x - (x0 + 0.5), bot.entity.position.z - (z0 + 5.5))
    await command(`/tp ${username} ${x0 + 12.5} ${g + 1} ${z0 - 2.5}`, '', 'Joiner steps away from the plot')
    for (let waited = 0; waited < 5000 && fromFront() < 10; waited += 100) await sleep(100)
    await command('/home client-1', de('Willkommen in client-1', 'Welcome to client-1'), '/home goes to the plot home, through xTeleport')
    for (let waited = 0; waited < 5000 && fromFront() >= 2; waited += 100) await sleep(100)
    check('Joiner is at the plot\'s front', fromFront() < 2, `at ${bot.entity.position}`)
  }
  finish()
}

// Jumps a few times, as Minecraft counts in the jump stat, which xStats reads at its next save.
async function jumps (times) {
  for (let i = 0; i < times; i++) {
    bot.setControlState('jump', true)
    await sleep(400)
    bot.setControlState('jump', false)
    await sleep(700)
  }
}

// Waits up to ms for test() to hold; whether it did.
async function waitFor (test, ms) {
  for (let waited = 0; waited < ms; waited += 200) {
    if (test()) return true
    await sleep(200)
  }
  return test()
}

// xStats as a player uses it, replies drawn from its lang/de.yml: their stats, a save that reads the
// jumps Minecraft counted, the leaderboard with them on it, and /stats private there and back.
async function xstats () {
  await command('/stats', de('Statistiken von', "'s stats"), '/stats answers in German')
  if (onMinestom) {
    // Minestom keeps no statistics, so no jumps: xStats' own sessions count Joiner's join, and a
    // board in the world is a text display Joiner sees above them, then gone once removed.
    await command('/xstats save', de('Gespeichert', 'Saved'), '/xstats save reads the session')
    await command('/leaderboard sessions', `${username}`, '/leaderboard sessions has the player on it')
    const board = () => Object.values(bot.entities).some((e) => e.name === 'text_display' && e.position.distanceTo(bot.entity.position) < 5)
    await command('/xstats board add sessions all', de('Tafel 1 aufgestellt', 'Placed board 1'), '/xstats board add places one where Joiner stands')
    check('Joiner sees the board, a text display', await waitFor(board, 10000), `entities ${JSON.stringify(Object.values(bot.entities).map((e) => e.name))}`)
    await command('/xstats board remove 1', de('Tafel 1 entfernt', 'Removed board 1'), '/xstats board remove takes it down')
    check('the board is gone', await waitFor(() => !board(), 5000), 'the text display is still there')
  } else {
    await jumps(3)
    await command('/xstats save', de('Gespeichert', 'Saved'), '/xstats save reads the jumps')
    await command('/leaderboard jumps', `${username}`, "/leaderboard jumps has the player on it")
  }
  await command('/stats private', de('verborgen', 'hidden'), '/stats private hides them from the website')
  await command('/stats private', de('wieder', 'again'), '/stats private shows them again')
  finish()
}

// xStats keeping the family's stats (xstats/bukkit/boot.sh --family): Joiner, an operator, chats
// through zChat, goes home through xTeleport, buys and sells through xMarket (paid through xMoney),
// rolls back a block they broke through xRewind, and kicks Friend through xBans. Each plugin's
// event reaches xStats on that plugin's own bus (FamilyHooks), and after a save each stat's
// leaderboard has the player it counted: Joiner, or Friend for the punishment.
async function xstatsFamily () {
  const friend = friendBot({ version: false })
  check('Friend joins', await friend.until(() => friend.spawned), 'Friend never spawned')
  await sleep(1500)
  await command('counted by xstats', `${username}: counted by xstats`, 'a chat line through zChat')
  await command('/sethome base', de('Zuhause gesetzt: base.', 'Set home base.'), 'a home through xTeleport')
  bot.chat(`/tp ${username} ~ ~ ~20`)
  await sleep(1500)
  await command('/home base', de('Willkommen in base.', 'Welcome to base.'), '/home teleports through xTeleport')
  // On Minestom there's no xMarket nor xRewind (vanilla mechanics): zChat, xTeleport and xBans.
  if (onMinestom) return xstatsFamilyEnd(friend, [['zchat_messages', username], ['xteleport_teleports', username], ['xbans_punishments', 'Friend']])
  await command(`/eco give ${username} 1000`, username, '/eco gives Joiner money through xMoney')
  await command('/shop buy stone 64', de('Gekauft: 64× Stone für $64.00.', 'Bought 64× Stone for $64.00.'), 'a purchase through xMarket')
  await sleep(500)
  const stone = bot.inventory.items().find((i) => i.name === 'stone')
  check('Joiner holds the stone bought', stone != null, `inventory ${JSON.stringify(bot.inventory.items().map((i) => i.name))}`)
  if (stone) {
    bot.setQuickBarSlot(stone.slot - 36)
    await sleep(500)
    await command('/sell hand', de('Verkauft: 64× Stone', 'Sold 64× Stone'), 'a sale through xMarket')
  }
  // A block Joiner breaks, logged by the world hooks, then rolled back: a rollback by Joiner.
  await command(`/gamemode creative ${username}`, '', 'Joiner is in creative mode')
  await sleep(1000)
  const spot = bot.entity.position.floored().offset(2, 0, 0)
  await command(`/setblock ${spot.x} ${spot.y} ${spot.z} minecraft:oak_planks`, '', 'a block to break is set')
  await sleep(1000)
  const planks = bot.blockAt(spot)
  check('the block to break is there', planks && planks.name === 'oak_planks', `found ${planks && planks.name}`)
  if (planks && planks.name === 'oak_planks') {
    try { await bot.dig(planks, true) } catch (e) { fail(`couldn't break the planks: ${e.message}`) }
    await sleep(1500)
    await command(`/xr rollback u:${username} t:1h r:10`, de('Zurückgesetzt', 'Rolled back'), 'a rollback through xRewind')
  }
  await xstatsFamilyEnd(friend, [['zchat_messages', username], ['xteleport_teleports', username], ['xmarket_bought', username],
    ['xmarket_sold', username], ['xrewind_rollbacks', username], ['xbans_punishments', 'Friend']])
}

// Joiner kicks Friend through xBans, xStats saves, and each stat's leaderboard has whom it counted.
async function xstatsFamilyEnd (friend, counted) {
  bot.chat('/kick Friend counted by xstats')
  check('a kick through xBans takes Friend off', await friend.until(() => friend.kicked != null), `kicked: ${friend.kicked}`)
  await sleep(1000)
  await command('/xstats save', de('Gespeichert', 'Saved'), '/xstats save writes what the hooks counted')
  for (const [stat, who] of counted) {
    await command(`/leaderboard ${stat}`, `1. ${who}`, `xStats counted ${stat} for ${who}`)
  }
  finish()
}

// xStats across a network: Joiner jumps on lobby, lobby saves, and the proxy's network leaderboard
// (read from the database the servers share, again once lobby's save reaches it) has Joiner on it.
async function xstatsNetwork () {
  await jumps(3)
  await command('/xstats save', de('Gespeichert', 'Saved'), "lobby's /xstats save reads the jumps")
  // The proxy reads the network's numbers again within its refresh (proxy.refresh-seconds: 5 here).
  let got = null
  for (let tries = 0; tries < 6 && got == null; tries++) {
    await sleep(3000)
    const from = heard.length
    bot.chat('/networkleaderboard jumps')
    got = await hear(username, from, 4000)
  }
  check("the proxy's /networkleaderboard jumps has Joiner, counted on lobby", got != null, `heard ${JSON.stringify(heard.slice(-6)).slice(0, 400)}`)
  await command(`/networkstats ${username}`, de('Statistiken von', "'s stats"), "the proxy's /networkstats answers in German")
  finish()
}

function finish () {
  clearTimeout(deadline)
  console.log(failures.length ? `CLIENT FAIL: ${failures.join('; ')}` : `CLIENT PASS: ${username} on ${bot.version || '?'}`)
  try { bot.quit() } catch {}
  // The quit reaches the server before the process ends.
  setTimeout(() => process.exit(failures.length ? 1 : 0), 1000)
}

bot.once('spawn', () => run().catch((e) => fail(`check threw: ${e.stack || e}`, true)))
