import { copyFileSync, mkdirSync, writeFileSync } from 'node:fs';
import { createRequire } from 'node:module';
import { dirname, resolve } from 'node:path';
import { fileURLToPath } from 'node:url';

const directory = dirname(fileURLToPath(import.meta.url));
const renderModule = process.argv[2];
const renderer = renderModule ? createRequire(import.meta.url)(resolve(renderModule)).Resvg : undefined;

const navy = '#07121D';
const surface = '#0D2030';
const edge = '#325870';
const cyan = '#39C9F5';
const cyanLight = '#96E4FC';
const white = '#ECF8FF';
const muted = '#ABC6D8';

// K is drawn as a vertical stem and two cut-back arms, with a square internal join.
const mark = 'M17 15H30V44L59 15H78L48 46H31V51H49L80 81H61L30 52V81H17Z';
const glyphs = {
    K: [43, 'M4 4V48 M42 4L4 34 M21 21L44 48'],
    Y: [44, 'M4 4L24 25L44 4 M24 25V48'],
    V: [49, 'M4 4L25 48H28L49 4'],
    E: [43, 'M42 4H4V48H42 M4 25H35'],
    R: [46, 'M4 48V4H34L42 11V20L34 27H4 M26 27L45 48'],
    O: [49, 'M15 4H39L48 13V38L38 48H14L4 38V14Z'],
    P: [43, 'M4 48V4H34L42 12V21L34 29H4'],
    S: [43, 'M42 4H14L4 12V20L12 26H34L42 33V40L33 48H4'],
    T: [47, 'M4 4H47 M25.5 4V48'],
};

function svg(width, height, title, description, body) {
    return `<svg xmlns="http://www.w3.org/2000/svg" width="${width}" height="${height}" viewBox="0 0 ${width} ${height}" role="img" aria-labelledby="title description">
  <title id="title">${title}</title>
  <desc id="description">${description}</desc>
${body}
</svg>
`;
}

function lettering(word, color, spacing = 12) {
    let position = 0;
    const characters = [];
    for (const letter of word) {
        const [width, path] = glyphs[letter];
        characters.push(`    <path transform="translate(${position} 0)" d="${path}"/>`);
        position += width + spacing;
    }
    return `<g fill="none" stroke="${color}" stroke-width="6.5" stroke-linecap="square" stroke-linejoin="bevel">\n${characters.join('\n')}\n  </g>`;
}

function tile(preset = false) {
    return `<rect x="3" y="3" width="94" height="94" rx="25" fill="${preset ? '#13344D' : surface}" stroke="${preset ? '#3A87AD' : '#325870'}" stroke-width="2"/>
  <path d="${mark}" fill="${preset ? cyanLight : cyan}"${preset ? ' transform="translate(4 4) scale(.8)"' : ''}/>
  ${preset ? '<path d="M77 69V86M68.5 77.5H85.5" fill="none" stroke="#ECF8FF" stroke-width="4" stroke-linecap="round"/>' : '<path d="M80 29V17H68" fill="none" stroke="#368AB9" stroke-width="2.5" stroke-linecap="round" stroke-linejoin="round"/>'}`;
}

function lineGrid(width, height, interval = 40) {
    const lines = [];
    for (let x = interval; x < width; x += interval) lines.push(`M${x} 0V${height}`);
    for (let y = interval; y < height; y += interval) lines.push(`M0 ${y}H${width}`);
    return lines.join(' ');
}

function titleArt(width, height) {
    const inset = Math.round(width * 0.063);
    const centerY = Math.round(height * 0.5);
    const tileCenterX = Math.round(width * 0.77);
    const tileSize = Math.round(height * 0.50);
    const tileX = tileCenterX - tileSize / 2;
    const tileY = centerY - tileSize / 2;
    const wordScale = width / 1065;
    const wordY = Math.round(centerY - 49 * wordScale);
    const sentenceY = Math.round(centerY + 36 * wordScale);
    const taglineSize = Math.round(25 * wordScale);
    const fieldInset = Math.round(height * 0.055);
    return svg(width, height, 'KYVERO', 'Cyan KYVERO monogram on navy, with a custom geometric wordmark.', `  <defs>
    <linearGradient id="ground" x2="1" y2="1">
      <stop stop-color="${navy}"/><stop offset="1" stop-color="#102D46"/>
    </linearGradient>
    <radialGradient id="blue-halo">
      <stop stop-color="#258DC9" stop-opacity=".32"/><stop offset="1" stop-color="#258DC9" stop-opacity="0"/>
    </radialGradient>
    <clipPath id="field"><rect x="${fieldInset}" y="${fieldInset}" width="${width - fieldInset * 2}" height="${height - fieldInset * 2}" rx="${fieldInset}"/></clipPath>
  </defs>
  <rect width="${width}" height="${height}" fill="url(#ground)"/>
  <g clip-path="url(#field)">
    <path d="${lineGrid(width, height)}" fill="none" stroke="#96E4FC" opacity=".055"/>
    <ellipse cx="${tileCenterX}" cy="${centerY}" rx="${Math.round(width * .32)}" ry="${Math.round(height * .76)}" fill="url(#blue-halo)"/>
    <g transform="translate(${tileCenterX} ${centerY}) scale(${tileSize / 100})">
      <rect x="-63" y="-63" width="126" height="126" rx="34" fill="none" stroke="#3B7A9C" stroke-width=".45"/>
      <rect x="-76" y="-76" width="152" height="152" rx="43" fill="none" stroke="#294D70" stroke-width=".35"/>
      <path d="M-101 0H-68 M68 0H101 M0-101V-68 M0 68V101" fill="none" stroke="#3C749A" stroke-width=".4"/>
      <g fill="${cyanLight}"><circle cx="-63" cy="0" r="1.6"/><circle cx="0" cy="63" r="1.6"/><circle cx="63" cy="0" r="1.6"/></g>
    </g>
  </g>
  <rect x="${fieldInset}" y="${fieldInset}" width="${width - fieldInset * 2}" height="${height - fieldInset * 2}" rx="${fieldInset}" fill="none" stroke="${edge}" stroke-width="2"/>
  <path d="M${inset} ${wordY - 27 * wordScale}h${34 * wordScale}" fill="none" stroke="${cyan}" stroke-linecap="round" stroke-width="${3 * wordScale}"/>
  <g transform="translate(${inset} ${wordY}) scale(${wordScale})">${lettering('KYVERO', white)}</g>
  <text x="${inset}" y="${sentenceY}" font-family="Segoe UI, sans-serif" font-size="${taglineSize}" font-weight="500" fill="${muted}">Deine Mods. Dein Menü.</text>
  <g transform="translate(${tileX} ${tileY}) scale(${tileSize / 100})">${tile()}</g>`);
}

function writeSvg(name, content) {
    writeFileSync(resolve(directory, `${name}.svg`), content);
}

function renderPng(name, document, size) {
    if (!renderer) return;
    const options = size ? { fitTo: { mode: 'width', value: size } } : {};
    const output = new renderer(document, options).render();
    writeFileSync(resolve(directory, `${name}.png`), output.asPng());
}

const coreIcon = svg(100, 100, 'KYVERO Core', 'Angular cyan K on a rounded navy tile.', `  ${tile()}`);
const presetIcon = svg(100, 100, 'KYVERO Preset', 'Cyan K with a plus on a rounded cyan tile.', `  ${tile(true)}`);
writeSvg('kyvero-core-icon', coreIcon);
writeSvg('kyvero-preset-icon', presetIcon);
for (const size of [64, 128, 256, 512, 1024]) {
    renderPng(`kyvero-core-icon-${size}`, coreIcon, size);
    renderPng(`kyvero-preset-icon-${size}`, presetIcon, size);
}

for (const variant of [
    { name: 'on-dark', color: white, accent: cyanLight },
    { name: 'on-light', color: '#0D2030', accent: '#006C99' },
]) {
    const wordmark = svg(352, 62, 'KYVERO', 'Custom geometric KYVERO lettering.', `  <g transform="translate(0 5)">${lettering('KYVERO', variant.color)}</g>`);
    const lockup = svg(590, 62, 'KYVERO Preset', 'Custom KYVERO lettering with a secondary Preset wordmark.', `  <g transform="translate(0 5)">${lettering('KYVERO', variant.color)}</g>
  <path d="M365 7V53" stroke="${variant.accent}" stroke-width="2"/>
  <g transform="translate(387 12) scale(.68)">${lettering('PRESET', variant.accent, 8)}</g>`);
    writeSvg(`kyvero-wordmark-${variant.name}`, wordmark);
    writeSvg(`kyvero-preset-wordmark-${variant.name}`, lockup);
    renderPng(`kyvero-wordmark-${variant.name}`, wordmark, 1056);
    renderPng(`kyvero-preset-wordmark-${variant.name}`, lockup, 1180);
}

for (const [name, width, height] of [
    ['github-readme-banner', 1600, 480],
    ['github-social-preview', 1280, 640],
    ['kyvero-project-cover', 1920, 1080],
]) {
    const artwork = titleArt(width, height);
    writeSvg(name, artwork);
    renderPng(name, artwork);
}

if (renderer) {
    for (const [name, path] of [
        ['kyvero-core-icon-128.png', '../core/src/main/resources/assets/kyvero/icon.png'],
        ['kyvero-preset-icon-128.png', '../preset-template/src/main/resources/assets/kyvero_preset/icon.png'],
    ]) {
        const destination = resolve(directory, path);
        mkdirSync(dirname(destination), { recursive: true });
        copyFileSync(resolve(directory, name), destination);
    }
}
