#!/usr/bin/env node
// Regenerates native/offsets.hpp and native/layout.hpp from cheats/offsets.json.
// Run after every new dump lands: node tooling/gen_offsets.js
// Node only, no deps — the phone can run this inside Termux.
'use strict';

const fs = require('fs');
const path = require('path');

const root = path.resolve(__dirname, '..');
const src = path.join(root, 'cheats', 'offsets.json');
const spec = JSON.parse(fs.readFileSync(src, 'utf8'));

const snake = (s) => s.toUpperCase().replace(/[^A-Z0-9]/g, '_');
const lines = [];

lines.push('// offsets lifted verbatim from the pinned dump. Do not hand-edit: regenerate');
lines.push('// from cheats/offsets.json with tooling/gen_offsets.js when a new dump lands.');
lines.push('#pragma once');
lines.push('#include <cstdint>');
lines.push('');
lines.push('namespace off {');
lines.push('');

let verified = 0;
let perBuild = 0;

for (const [chainName, node] of Object.entries(spec.chain)) {
  if (!node.fields) continue;
  lines.push(`// ${chainName}` + (node.class ? ` — ${node.class} @ line ${node.line || '?'}` : ''));
  for (const [field, meta] of Object.entries(node.fields)) {
    const name = snake(`${chainName.slice(0, 4)}_${field}`);
    const mark = meta.status === 'verified' ? 'verified' : 'per_build';
    if (meta.status === 'verified') verified++; else perBuild++;
    lines.push(`constexpr uintptr_t ${name} = ${meta.off}; // ${mark}`);
  }
  lines.push('');
}

lines.push('// HitPart bone ids, Head is the bottom of the ladder on purpose');
lines.push('constexpr int BONE_HEAD = 0;');
lines.push('constexpr int BONE_NECK = 1;');
lines.push('constexpr int BONE_CHEST = 2;');
lines.push('constexpr int BONE_HIPS = 3;');
lines.push('');
lines.push('} // namespace off');
lines.push('');

fs.writeFileSync(path.join(root, 'native', 'offsets.hpp'), lines.join('\n'));

console.log(`offsets.hpp written — ${verified} verified, ${perBuild} per_build`);
if (spec.version_verdict && spec.version_verdict.state !== 'STRUCTURE_VERIFIED') {
  console.log(`verdict: ${spec.version_verdict.state}`);
  console.log('per_build rows must be re-pinned on device before they are trusted');
}
