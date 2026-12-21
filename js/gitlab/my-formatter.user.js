// ==UserScript==
// @name         Go/PHP my formatter (GitLab diffs)
// @include      https://gitlab.*/*/-/merge_requests/*
// @grant        none
// ==/UserScript==

// Which alignments are on; each is independent of the other.
const FEATURES = { parameters: true, assignments: true };

// Each language: how to find a signature, and how to split a param line into the cell to align and the gap after it.
const KINDS = [
	{
		// Go: `func` up to `{`, and interface bodies. A param line is indent, name(s), gap, type.
		signature: /\bfunc\b[^{]*|\binterface\s*\{[^}]*/g,
		param: (line) => {
			const m = /^(\s+)(\w+(?:, \w+)*)( +)(\S.*,)(?: +\/\/.*)?$/.exec(line);
			return m && { indent: m[1], cell: m[2].length };
		},
	},
	{
		// PHP: `function` up to `{` or `;`. A param line is indent, modifiers and type, `$name`; the name is the aligned column.
		signature: /\bfunction\b[^{;]*/g,
		param: (line) => {
			const m = /^(\s+)((?:[^\s$,()][^$,()]*?)?) ?(\$\w+.*?,?)$/.exec(line);
			return m && { indent: m[1], cell: m[2].length };
		},
	},
];

// Languages whose assignment statements are aligned; other files in a merge request are left alone.
const ASSIGN_LANGS = ['go', 'php', 'sh'];

// An assignment line: indent, assignable (no spaces, except after a comma), operator (`=`, `:=`, `+=`, `.=`, `??=`, ...), the rest.
// Not comparisons (`==`, `<=`, `!=`), `=>` or comments. PHP lines ending with a comma are parameters with a default (see `assignPads`).
const ASSIGN = /^(\s*)(?!\/\/|\/\*|#)((?:[^\s=!<>(){};:,]|->)+(?:, ?(?:[^\s=!<>(){};:,]|->)+)*) +(:=|(?:\?\?|<<|>>|&\^|[-+*\/%&|^.])?=)(?![=>]) *(.*)$/;

// A shell assignment line: indent, the name (behind `local`/`export`/... and flags, if any), `=` or `+=`, a value. The value
// must be one word (quotes, `$(...)` and `(...)` arrays allowed), so that, as in the plugin, `A=1 cmd`, `local a=1 b=2` and
// `local a=1 b` are not assignment statements.
const SH_ASSIGN = /^(\s*)((?:(?:local|export|readonly|declare|typeset)(?: +-\w+)* +)?[A-Za-z_]\w*(?:\[[^\]]*\])?)(\+?=)((?:"(?:[^"\\]|\\.)*"|'[^']*'|\([^)]*\)|[^\s"'()#])*)(?:\s+#.*)?\s*$/;

/** For consecutive same-indent assignment lines, operators are right-aligned (`:=` over ` =`): [{line, at, n}] like `pads`. */
function assignPads(lines, lang) {
	const minGap = lang === 'sh' ? 0 : 1; // shell has no space before `=`; the padding is only displayed
	const out = [];
	let run = [];
	const flush = () => {
		const w = Math.max(0, ...run.map((r) => r.cell));
		for (const r of run) out.push({ line: r.line, at: r.indent.length + r.lhs.length, n: w - r.cell + minGap });
		run = [];
	};
	lines.forEach((l, line) => {
		const m = lang === 'sh' ? SH_ASSIGN.exec(l) : lang === 'php' && /,\s*$/.test(l) ? null : ASSIGN.exec(l);
		if (!m || (run.length && run[0].indent !== m[1])) flush();
		if (m) run.push({ line, indent: m[1], lhs: m[2], cell: m[2].length + m[3].length });
	});
	flush();
	return out;
}

// A PHP class property line: indent, modifiers and type (starting with a modifier, so not `const`), gap, `$name`, the gap
// before the default's `=` and the `=`, if there is a default. One property per line: `private $a, $b;` does not match.
const PROPERTY = /^(\s+)((?:public|protected|private|var|static|readonly|final|abstract)\b[^$=;]*?)( +)(\$\w+)( *)(?:(=)(?![=>]).*?)?;\s*(?:(?:\/\/|#|\/\*).*)?$/;

/**
 * For consecutive same-indent PHP property lines, the `$name` column (a parameters feature) and the default's `=` (an
 * assignments feature): [{line, at, n}] like `pads`. The `=` is measured as if the names were already aligned.
 */
function propertyPads(lines, features) {
	const out = [];
	let run = [];
	const flush = () => {
		const widestPrefix = Math.max(0, ...run.map((r) => r.prefix.length));
		if (features.parameters) {
			for (const r of run) out.push({ line: r.line, at: r.indent.length + r.prefix.length, n: widestPrefix - r.prefix.length + 1 });
		}
		if (features.assignments) {
			let defaults = [];
			const flushDefaults = () => {
				const w = Math.max(0, ...defaults.map((r) => r.cell));
				for (const r of defaults) out.push({ line: r.line, at: r.indent.length + r.prefix.length + r.gap.length + r.name.length, n: w - r.cell + 1 });
				defaults = [];
			};
			for (const r of run) {
				if (!r.op) { flushDefaults(); continue; }
				const nameColumn = features.parameters ? widestPrefix + 1 : r.prefix.length + r.gap.length;
				defaults.push({ ...r, cell: nameColumn + r.name.length + r.op.length });
			}
			flushDefaults();
		}
		run = [];
	};
	lines.forEach((l, line) => {
		const m = PROPERTY.exec(l);
		if (!m || (run.length && run[0].indent !== m[1])) flush();
		if (m) run.push({ line, indent: m[1], prefix: m[2], gap: m[3], name: m[4], op: m[6] });
	});
	flush();
	return out;
}

// A PHP named argument line: indent, `name:` (not `::` or `default:`), gap, the value. A line ending with `;` is a
// statement (`default: return;`), not an argument.
const NAMED_ARG = /^(\s+)(?!default:)([A-Za-z_]\w*:)(?!:)( *)(\S(?:.*[^;\s])?)\s*$/;

/** The brackets [line] opens but does not close, outside strings: a value that goes on to the next lines. */
const openBrackets = (line) => {
	let depth = 0;
	for (const c of line.replace(/"(?:[^"\\]|\\.)*"|'(?:[^'\\]|\\.)*'/g, '')) depth += '([{'.includes(c) ? 1 : ')]}'.includes(c) ? -1 : 0;
	return depth;
};

/**
 * For consecutive same-indent PHP named argument lines, the value column (a parameters feature): [{line, at, n}] like
 * `pads`. As in the plugin, the first line of a multi-line value joins the run and the next argument starts a new one.
 */
function namedArgPads(lines) {
	const out = [];
	let run = [];
	const flush = () => {
		const w = Math.max(0, ...run.map((r) => r.name.length));
		for (const r of run) out.push({ line: r.line, at: r.indent.length + r.name.length, n: w - r.name.length + 1 });
		run = [];
	};
	lines.forEach((l, line) => {
		const m = NAMED_ARG.exec(l);
		if (!m || (run.length && run[0].indent !== m[1])) flush();
		if (!m) return;
		run.push({ line, indent: m[1], name: m[2] });
		if (openBrackets(m[4]) > 0) flush();
	});
	flush();
	return out;
}

/** For consecutive same-indent param lines: [{line, at, n}] = set the gap at column `at` to `n` spaces. */
function paramPads(lines) {
	const text = lines.join('\n');
	const out = [];
	for (const { signature, param } of KINDS) {
		for (const sig of text.matchAll(signature)) {
			const firstParamLine = text.slice(0, sig.index).split('\n').length; // the signature's own first line is skipped
			let run = [];
			const flush = () => {
				const w = Math.max(0, ...run.map((r) => r.p.cell));
				for (const r of run) out.push({ line: r.line, at: r.p.indent.length + r.p.cell, n: w && w - r.p.cell + 1 });
				run = [];
			};
			sig[0].split('\n').slice(1).forEach((l, i) => {
				const p = param(l);
				if (!p || (run.length && run[0].p.indent !== p.indent)) flush();
				if (p) run.push({ line: firstParamLine + i, p });
			});
			flush();
		}
	}
	return out;
}

// A trailing comment (`//`, `/*`, `#`) and the spaces in front of it; quotes before it must be closed.
const COMMENT = /^((?:[^"'`]|"(?:[^"\\]|\\.)*"|'(?:[^'\\]|\\.)*'|`[^`]*`)*?\S)( +)(?:\/\/|\/\*|#)/;

/**
 * Keeps trailing comments in their column: where the gaps before a line's comment grow by k in all (a PHP property has
 * two) and the comment has at least k + 1 spaces in front, k of them are removed.
 */
function commentPads(lines, padded) {
	const growthPerLine = new Map();
	for (const p of padded) {
		const line = lines[p.line];
		const m = COMMENT.exec(line);
		if (!m || m[1].length <= p.at) continue;
		growthPerLine.set(p.line, (growthPerLine.get(p.line) ?? 0) + p.n - /^ */.exec(line.slice(p.at))[0].length);
	}
	return [...growthPerLine].flatMap(([line, grow]) => {
		const m = COMMENT.exec(lines[line]);
		return grow > 0 && m[2].length > grow ? [{ line, at: m[1].length, n: m[2].length - grow }] : [];
	});
}

/**
 * The gaps of every enabled feature; `lang` is the language of the file the lines are from, if known. Gaps on one line
 * come right to left, so that applying them in order leaves the columns of the next one in place.
 */
function pads(lines, lang, features = FEATURES) {
	const padded = [
		...(features.parameters ? paramPads(lines) : []),
		...(features.assignments && ASSIGN_LANGS.includes(lang) ? assignPads(lines, lang) : []),
		...(lang === 'php' ? propertyPads(lines, features) : []),
		...(features.parameters && lang === 'php' ? namedArgPads(lines) : []),
	];
	return [...padded, ...commentPads(lines, padded)].sort((a, b) => a.line - b.line || b.at - a.at);
}

if (typeof module !== 'undefined') module.exports = { pads };

if (typeof document !== 'undefined') {
	const setGap = (el, at, n) => {
		const walker = document.createTreeWalker(el, NodeFilter.SHOW_TEXT);
		for (let node = walker.nextNode(); node; node = walker.nextNode()) {
			if (at >= node.length) { at -= node.length; continue; }
			node.data = node.data.slice(0, at) + ' '.repeat(n) + node.data.slice(at).replace(/^ +/, '');
			return;
		}
	};

	// The path of the file a diff table belongs to, from the header of the nearest enclosing element that has one.
	const filePath = (tbody) => {
		for (let node = tbody.parentElement; node; node = node.parentElement) {
			const header = node.querySelector('[data-testid="rd-diff-file-header"]');
			if (!header) continue;
			try {
				const copy = header.querySelector('[data-testid="rd-diff-file-copy-clipboard"]');
				return JSON.parse(copy.dataset.clipboardText).text;
			} catch (e) {
				const link = header.querySelector('a[href]');
				return link && decodeURIComponent(new URL(link.href).pathname);
			}
		}
	};

	/** The language of a diff table, from its file's extension (`go`, `php`, ...); `.bash` and `.zsh` are `sh`. */
	const detectLang = (tbody) => {
		const ext = /\.([^./]+)$/.exec(filePath(tbody) ?? '')?.[1].toLowerCase();
		return ext === 'bash' || ext === 'zsh' ? 'sh' : ext;
	};

	const alignTable = (tbody) => {
		// The hunk header ends with the enclosing declaration (e.g. `type X interface {`); it is context for the first rows.
		const header = (tbody.querySelector('.rd-hunk-header-content')?.textContent ?? '').replace(/^@@.*?@@ ?/, '');
		for (const side of ['old', 'new']) {
			let segment = [{ text: header }], prev = null;
			const flush = () => {
				const lang = detectLang(tbody);
				for (const p of pads(segment.map((r) => r.text), lang)) if (segment[p.line].el) setGap(segment[p.line].el, p.at, p.n);
				segment = [];
			};
			for (const tr of tbody.querySelectorAll('tr.rd-hunk-lines')) {
				const el = tr.querySelector(`td.rd-line-content[data-position="${side}"] span.line`);
				if (!el) continue;
				const no = +tr.querySelector(`td.rd-line-number[data-position="${side}"] a`).dataset.lineNumber;
				if (prev !== null && no !== prev + 1) flush();
				segment.push({ el, text: el.textContent });
				prev = no;
			}
			flush();
		}
	};

	const run = () => {
		observer.disconnect(); // our own edits must not retrigger us
		document.querySelectorAll('table.rd-text-view-root tbody').forEach(alignTable);
		observer.observe(document.body, { childList: true, subtree: true });
	};
	let timer;
	const observer = new MutationObserver(() => { clearTimeout(timer); timer = setTimeout(run, 200); });
	run();
}
