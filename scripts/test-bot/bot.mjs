// A small bot for trying OpenCord's buttons, selects, slash commands and modals.
// No dependencies: Node 22+ (built-in WebSocket and fetch).
//
//   node scripts/test-bot/bot.mjs
//
// The bot token goes in scripts/test-bot/token.txt (gitignored). The commands are
// registered in testing_server only, so they show up right away.

import { readFileSync } from "node:fs";
import { dirname, join } from "node:path";
import { fileURLToPath } from "node:url";

const GUILD_ID = process.env.GUILD_ID ?? "909587039303905290";
const API = "https://discord.com/api/v10";
const here = dirname(fileURLToPath(import.meta.url));
const TOKEN = readFileSync(join(here, "token.txt"), "utf8").trim();

const EPHEMERAL = 1 << 6;
const COMPONENTS_V2 = 1 << 15;

async function api(method, path, body) {
    const res = await fetch(API + path, {
        method,
        headers: { Authorization: `Bot ${TOKEN}`, "Content-Type": "application/json" },
        body: body === undefined ? undefined : JSON.stringify(body),
    });
    const text = await res.text();
    if (!res.ok) throw new Error(`${method} ${path}: ${res.status} ${text}`);
    return text ? JSON.parse(text) : null;
}

const commands = [
    { name: "buttons", description: "A message with every kind of button and a select menu" },
    {
        name: "echo",
        description: "Repeats what you give it",
        options: [
            { type: 3, name: "text", description: "What to say", required: true },
            {
                type: 4, name: "times", description: "How often",
                choices: [{ name: "once", value: 1 }, { name: "twice", value: 2 }, { name: "three times", value: 3 }],
            },
            { type: 5, name: "loud", description: "In capitals" },
            { type: 6, name: "user", description: "Someone to mention" },
            { type: 7, name: "channel", description: "A channel to mention" },
            { type: 8, name: "role", description: "A role to mention" },
            { type: 10, name: "number", description: "A number with decimals", min_value: 0, max_value: 100 },
        ],
    },
    {
        name: "fruit",
        description: "Pick a fruit, with suggestions while typing",
        options: [{ type: 3, name: "name", description: "The fruit", required: true, autocomplete: true }],
    },
    { name: "secret", description: "An answer only you can see" },
    { name: "slow", description: "Thinks for a few seconds before answering" },
    { name: "form", description: "Opens a form" },
    { name: "fail", description: "Never answers, so the interaction fails" },
    { name: "v2", description: "A message made of the newer layout components" },
    {
        name: "file",
        description: "Says what file you gave it",
        options: [{ type: 11, name: "file", description: "Any file", required: true }],
    },
    {
        name: "group",
        description: "A command with subcommands",
        options: [
            { type: 1, name: "hello", description: "Says hello" },
            {
                type: 1, name: "add", description: "Adds two numbers",
                options: [
                    { type: 4, name: "a", description: "First", required: true },
                    { type: 4, name: "b", description: "Second", required: true },
                ],
            },
        ],
    },
];

const FRUITS = ["apple", "apricot", "banana", "blueberry", "cherry", "grape", "kiwi", "lemon", "mango", "melon", "orange", "peach", "pear", "plum", "strawberry"];

function buttonsMessage(note) {
    return {
        content: note ?? "Buttons and a select menu:",
        components: [
            {
                type: 1,
                components: [
                    { type: 2, style: 1, label: "Primary", custom_id: "btn:primary" },
                    { type: 2, style: 2, label: "Secondary", custom_id: "btn:secondary", emoji: { name: "🦊" } },
                    { type: 2, style: 3, label: "Success", custom_id: "btn:success" },
                    { type: 2, style: 4, label: "Danger", custom_id: "btn:danger" },
                ],
            },
            {
                type: 1,
                components: [
                    { type: 2, style: 5, label: "Open link", url: "https://github.com/MateriiApps/OpenCord" },
                    { type: 2, style: 2, label: "Disabled", custom_id: "btn:disabled", disabled: true },
                    { type: 2, style: 2, label: "Never answers", custom_id: "btn:fail" },
                ],
            },
            {
                type: 1,
                components: [{
                    type: 3,
                    custom_id: "select:fruit",
                    placeholder: "Choose fruits",
                    min_values: 1,
                    max_values: 3,
                    options: [
                        { label: "Apple", value: "apple", description: "Crunchy", emoji: { name: "🍎" } },
                        { label: "Banana", value: "banana", emoji: { name: "🍌" } },
                        { label: "Cherry", value: "cherry", default: true },
                        { label: "Grape", value: "grape" },
                    ],
                }],
            },
            {
                type: 1,
                components: [{ type: 5, custom_id: "select:user", placeholder: "Choose a member" }],
            },
        ],
    };
}

const v2Message = {
    flags: COMPONENTS_V2,
    components: [
        {
            type: 17, // container
            accent_color: 0xE8A23B,
            components: [
                { type: 10, content: "## A container\nWith **markdown** text, a separator and a section." },
                { type: 14, divider: true, spacing: 1 },
                {
                    type: 9, // section
                    components: [{ type: 10, content: "A section with a button on its side" }],
                    accessory: { type: 2, style: 1, label: "Press", custom_id: "btn:v2" },
                },
                {
                    type: 12, // media gallery
                    items: [{ media: { url: "https://cdn.discordapp.com/embed/avatars/0.png" }, description: "An avatar" }],
                },
            ],
        },
        { type: 10, content: "-# Text outside the container" },
    ],
};

function optionValues(options) {
    const out = {};
    for (const o of options ?? []) out[o.name] = o.options ? optionValues(o.options) : o.value;
    return out;
}

async function respond(interaction, type, data) {
    await api("POST", `/interactions/${interaction.id}/${interaction.token}/callback`, { type, data });
}

async function handle(interaction) {
    const who = interaction.member?.user ?? interaction.user;
    switch (interaction.type) {
        case 2: { // command
            const name = interaction.data.name;
            const opts = optionValues(interaction.data.options);
            console.log(`/${name}`, JSON.stringify(opts));
            if (name === "buttons") return respond(interaction, 4, buttonsMessage());
            if (name === "echo") {
                let text = opts.loud ? opts.text.toUpperCase() : opts.text;
                const extra = [
                    opts.user && `<@${opts.user}>`,
                    opts.channel && `<#${opts.channel}>`,
                    opts.role && `<@&${opts.role}>`,
                    opts.number !== undefined && `number ${opts.number}`,
                ].filter(Boolean).join(" ");
                text = Array(opts.times ?? 1).fill(text).join("\n") + (extra ? `\n${extra}` : "");
                return respond(interaction, 4, { content: text, allowed_mentions: { parse: [] } });
            }
            if (name === "fruit") return respond(interaction, 4, { content: `You picked ${opts.name}` });
            if (name === "secret") return respond(interaction, 4, { content: "Only you can see this one.", flags: EPHEMERAL });
            if (name === "slow") {
                await respond(interaction, 5);
                await new Promise(r => setTimeout(r, 4000));
                return api("PATCH", `/webhooks/${interaction.application_id}/${interaction.token}/messages/@original`, { content: "Done thinking." });
            }
            if (name === "form") {
                return respond(interaction, 9, {
                    custom_id: "modal:form",
                    title: "A form",
                    components: [
                        { type: 1, components: [{ type: 4, custom_id: "name", label: "Name", style: 1, required: true, max_length: 32, placeholder: "Your name" }] },
                        { type: 1, components: [{ type: 4, custom_id: "about", label: "About you", style: 2, required: false, max_length: 400 }] },
                    ],
                });
            }
            if (name === "fail") return; // no answer
            if (name === "v2") return respond(interaction, 4, v2Message);
            if (name === "file") {
                const att = interaction.data.resolved?.attachments?.[opts.file];
                return respond(interaction, 4, { content: `Got ${att?.filename} (${att?.size} bytes)` });
            }
            if (name === "group") {
                if (opts.hello !== undefined) return respond(interaction, 4, { content: `Hello, ${who.global_name ?? who.username}` });
                if (opts.add) return respond(interaction, 4, { content: `${opts.add.a} + ${opts.add.b} = ${opts.add.a + opts.add.b}` });
            }
            return respond(interaction, 4, { content: `Unknown command ${name}` });
        }
        case 3: { // component
            const id = interaction.data.custom_id;
            console.log("component", id, JSON.stringify(interaction.data.values ?? []));
            if (id === "btn:fail") return;
            if (id === "btn:v2") return respond(interaction, 4, { content: "Pressed the button in the container", flags: EPHEMERAL });
            if (id.startsWith("select:")) {
                const values = interaction.data.values.join(", ");
                return respond(interaction, 4, { content: `${who.username} chose ${values}`, flags: EPHEMERAL });
            }
            // Buttons edit the message they're on
            return respond(interaction, 7, buttonsMessage(`${who.username} pressed **${id.slice(4)}** at ${new Date().toLocaleTimeString()}`));
        }
        case 4: { // autocomplete
            const focused = interaction.data.options.find(o => o.focused);
            const typed = String(focused?.value ?? "").toLowerCase();
            const choices = FRUITS.filter(f => f.includes(typed)).slice(0, 25).map(f => ({ name: f, value: f }));
            return respond(interaction, 8, { choices });
        }
        case 5: { // modal submit
            const fields = {};
            for (const row of interaction.data.components) for (const c of row.components) fields[c.custom_id] = c.value;
            console.log("modal", JSON.stringify(fields));
            return respond(interaction, 4, { content: `Form: name **${fields.name}**, about: ${fields.about || "(empty)"}` });
        }
    }
}

async function main() {
    const app = await api("GET", "/applications/@me");
    await api("PUT", `/applications/${app.id}/guilds/${GUILD_ID}/commands`, commands);
    console.log(`Registered ${commands.length} commands for ${app.name} in ${GUILD_ID}`);
    connect();
}

function connect(resume) {
    const ws = new WebSocket("wss://gateway.discord.gg/?v=10&encoding=json");
    let seq = resume?.seq ?? null;
    let session = resume;
    let heartbeat;
    ws.onmessage = async ({ data }) => {
        const msg = JSON.parse(data);
        if (msg.s) seq = msg.s;
        if (msg.op === 10) {
            heartbeat = setInterval(() => ws.send(JSON.stringify({ op: 1, d: seq })), msg.d.heartbeat_interval);
            if (session) ws.send(JSON.stringify({ op: 6, d: { token: TOKEN, session_id: session.id, seq } }));
            else ws.send(JSON.stringify({ op: 2, d: { token: TOKEN, intents: 0, properties: { os: "linux", browser: "opencord-test-bot", device: "opencord-test-bot" } } }));
        } else if (msg.op === 0 && msg.t === "READY") {
            session = { id: msg.d.session_id };
            console.log(`Connected as ${msg.d.user.username}`);
        } else if (msg.op === 0 && msg.t === "INTERACTION_CREATE") {
            handle(msg.d).catch(e => console.error(e));
        } else if (msg.op === 7 || msg.op === 9) {
            if (msg.op === 9 && !msg.d) session = undefined;
            ws.close();
        }
    };
    ws.onclose = () => {
        clearInterval(heartbeat);
        setTimeout(() => connect(session && { ...session, seq }), 2000);
    };
}

main().catch(e => { console.error(e); process.exit(1); });
