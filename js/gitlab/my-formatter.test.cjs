// Run: node js/gitlab/my-formatter.test.cjs
const assert = require('node:assert');
const { pads } = require('./my-formatter.user.js');

/** Applies the computed gaps to the text, like the DOM glue does. */
function render(src, lang, features) {
	const lines = src.split('\n');
	for (const p of pads(lines, lang, features)) lines[p.line] = lines[p.line].slice(0, p.at) + ' '.repeat(p.n) + lines[p.line].slice(p.at).replace(/^ +/, '');
	return lines.join('\n');
}

const cases = {
	'interface method, hunk header supplies `interface {`': [
		`type UserRepo interface {
    FindUser(ctx context.Context, project, internalID string) (*User, error)
    FindUsersByContactLink(
        ctx context.Context,
        project string,
        field string,
        linkPrefix string,
        afterInternalID string,
        limit int,
    ) ([]User, error)
}`,
		`type UserRepo interface {
    FindUser(ctx context.Context, project, internalID string) (*User, error)
    FindUsersByContactLink(
        ctx             context.Context,
        project         string,
        field           string,
        linkPrefix      string,
        afterInternalID string,
        limit           int,
    ) ([]User, error)
}`,
	],
	'method with receiver': [
		`func (r *userRepo) FindUsersByContactLink(
    ctx context.Context,
    project string,
    limit int,
) ([]User, error) {
    err := r.db.WithContext(ctx).
        Where(
            "a = ? AND b > ?",
            project,
        )
}`,
		`func (r *userRepo) FindUsersByContactLink(
    ctx     context.Context,
    project string,
    limit   int,
) ([]User, error) {
    err := r.db.WithContext(ctx).
        Where(
            "a = ? AND b > ?",
            project,
        )
}`,
	],
	'go: function literal passed as an argument': [
		`app := fx.New(
    fx.Invoke(func(
        lc fx.Lifecycle,
        userRepo repositories.UserRepository,
        metrics *prometheus.ConsumedEventsMetrics,
    ) {
    }),
)`,
		`app := fx.New(
    fx.Invoke(func(
        lc       fx.Lifecycle,
        userRepo repositories.UserRepository,
        metrics  *prometheus.ConsumedEventsMetrics,
    ) {
    }),
)`,
	],
	'go: spaces before a parameter\'s trailing comment absorb the padding': [
		`func f(
    a int,         // a
    bbbbbb string, // b
    c bool,
) {`,
		`func f(
    a      int,    // a
    bbbbbb string, // b
    c      bool,
) {`,
	],
	'php: closure': [
		`$f = function (
    int $id,
    ?DateTime $createdAt,
) use ($x) {
};`,
		`$f = function (
    int       $id,
    ?DateTime $createdAt,
) use ($x) {
};`,
	],
	'single-line signature is untouched': [
		`func f(ctx context.Context, a, b int, rest ...string) error {`,
		`func f(ctx context.Context, a, b int, rest ...string) error {`,
	],
	'grouped names, variadic, generics, comment splits': [
		`func f(
    a, b int,
    cc []string,
    // note
    ddd ...any,
    e List[int],
) {`,
		`func f(
    a, b int,
    cc   []string,
    // note
    ddd ...any,
    e   List[int],
) {`,
	],
	'php: names align after types and modifiers': [
		`<?php
function f(
    int $id,
    string $name,
    ?DateTime $createdAt = null,
) {`,
		`<?php
function f(
    int       $id,
    string    $name,
    ?DateTime $createdAt = null,
) {`,
	],
	'php: constructor promotion, untyped, blank line splits': [
		`public function __construct(
    private readonly int $id,
    string $name,
    $raw,

    int $a,
    ?string $bb
) {`,
		`public function __construct(
    private readonly int $id,
    string               $name,
                         $raw,

    int     $a,
    ?string $bb
) {`,
	],
	'php: single-line signature and abstract method are untouched': [
		`function f(int $a, string $b) {
abstract public function g(int $a);`,
		`function f(int $a, string $b) {
abstract public function g(int $a);`,
	],
};

const assignmentCases = {
	'go: =, := and += are right-aligned': ['go', [
		`a := 1
b = 2
c += 3`,
		`a := 1
b  = 2
c += 3`,
	]],
	'go: long selectors, blank line splits': ['go', [
		`var msg asyncapi.Message
msg.Payload.EventId = "event-1"
msg.Payload.Payload.UserExternalId = userID

msg.A = 1
msg.Long = 2
return msg`,
		`var msg asyncapi.Message
msg.Payload.EventId                = "event-1"
msg.Payload.Payload.UserExternalId = userID

msg.A    = 1
msg.Long = 2
return msg`,
	]],
	'go: a multi-line call may start on an assignment line': ['go', [
		`expiresAt := time.Now().Unix()
claims := jwt.MapClaims(req.Payload)
claims["exp"] = expiresAt
token, err := jwt.NewWithClaims(jwt.SigningMethodHS256,`,
		`expiresAt    := time.Now().Unix()
claims       := jwt.MapClaims(req.Payload)
claims["exp"] = expiresAt
token, err   := jwt.NewWithClaims(jwt.SigningMethodHS256,`,
	]],
	'go: comparisons, comments and `if x :=` are not assignments': ['go', [
		`if a == b {
// x = 1
if y := f(); y != 0 {
z <= 1`,
		`if a == b {
// x = 1
if y := f(); y != 0 {
z <= 1`,
	]],
	'php: =, .= and ??=': ['php', [
		`$a = 1;
$this->name .= 2;
$bb ??= 3;`,
		`$a           = 1;
$this->name .= 2;
$bb        ??= 3;`,
	]],
	'php: array keys and parameter defaults are not assignments': ['php', [
		`'a' => 1,
$long = null,
$x => 2`,
		`'a' => 1,
$long = null,
$x => 2`,
	]],
	'sh: = and += right-aligned, no space before the operator': ['sh', [
		`a=1
bbb="x y"
cc+=3
arr=(1 2)
d=$(cmd arg) # comment`,
		`a  =1
bbb="x y"
cc+=3
arr=(1 2)
d  =$(cmd arg) # comment`,
	]],
	'sh: local, export and declare with flags, groups per indent': ['sh', [
		`f() {
  local x=1
  yy=2

  export zzz=3
  declare -r w=4
}`,
		`f() {
  local x=1
  yy     =2

  export zzz  =3
  declare -r w=4
}`,
	]],
	'sh: a command environment and several assignments end the group': ['sh', [
		`a=1
A=1 cmd
bbb=2
local x=1 y=2
cc=3
local x=1 y
d=4
ee=5`,
		`a=1
A=1 cmd
bbb=2
local x=1 y=2
cc=3
local x=1 y
d =4
ee=5`,
	]],
	'go: spaces before a trailing comment absorb the padding, if there are enough': ['go', [
		`variable1 = 1 // this is 1
var2 = 2      // this is 2
v3 := 3       /* three */
s = "a  // b" // quoted
v5 = 5     // only N spaces`,
		`variable1 = 1 // this is 1
var2      = 2 // this is 2
v3       := 3 /* three */
s         = "a  // b" // quoted
v5        = 5     // only N spaces`,
	]],
	'php: spaces before a trailing comment absorb the padding': ['php', [
		`$variable1 = 1; // this is 1
$var2 = 2;      # this is 2`,
		`$variable1 = 1; // this is 1
$var2      = 2; # this is 2`,
	]],
	'php: class properties align the name and the default': ['php', [
		`class A {
    private ?SpanInterface $span = null;
    private ?ScopeInterface $scope = null;
    public int $id;
    protected static array $items = [];
}`,
		`class A {
    private ?SpanInterface  $span  = null;
    private ?ScopeInterface $scope = null;
    public int              $id;
    protected static array  $items = [];
}`,
	]],
	'php: both property gaps come out of the spaces before a trailing comment': ['php', [
		`    private int $a = 1;            // a
    private string $bbbb = 'b'; // b`,
		`    private int    $a    = 1;      // a
    private string $bbbb = 'b'; // b`,
	]],
	'php: constants and multi-property lines are not properties': ['php', [
		`    const A = 1;
    public const BBB = 2;
    private $x, $y;
    private int $zzz;`,
		`    const A = 1;
    public const BBB = 2;
    private $x, $y;
    private int $zzz;`,
	]],
	'php: named arguments align the value': ['php', [
		`$t = (new Factory())->create(
    endpoint: rtrim($this->endpoint, '/'),
    contentType: ContentTypes::JSON,
    timeout: 0.5,      // seconds
    maxRetries: 0,
);`,
		`$t = (new Factory())->create(
    endpoint:    rtrim($this->endpoint, '/'),
    contentType: ContentTypes::JSON,
    timeout:     0.5,  // seconds
    maxRetries:  0,
);`,
	]],
	'php: positional arguments, multi-line values and statements end the run': ['php', [
		`f(
    $first,
    a: 1,
    bbb: 2,
    $positional,
    cc: [
        'k' => 1,
    ],
    dddd: 4,
    e: 5,
);
Foo::bar();
default: return;
g(x: 1, yyy: 2);`,
		`f(
    $first,
    a:   1,
    bbb: 2,
    $positional,
    cc: [
        'k' => 1,
    ],
    dddd: 4,
    e:    5,
);
Foo::bar();
default: return;
g(x: 1, yyy: 2);`,
	]],
	'sh: spaces before a trailing comment absorb the padding': ['sh', [
		`a=1   # one
bbb=2 # two`,
		`a  =1 # one
bbb=2 # two`,
	]],
	'other languages are left alone': ['py', [
		`a = 1
bbb = 2`,
		`a = 1
bbb = 2`,
	]],
};

for (const [name, [input, expected]] of Object.entries(cases)) {
	assert.strictEqual(render(input), expected, name);
	console.log('ok -', name);
}

for (const [name, [lang, [input, expected]]] of Object.entries(assignmentCases)) {
	assert.strictEqual(render(input, lang), expected, name);
	console.log('ok -', name);
}

const both = `func f(
    a int,
    bbb string,
) {
    x := 1
    yyy = 2`;
const features = {
	'both on': [{ parameters: true, assignments: true }, `func f(
    a   int,
    bbb string,
) {
    x  := 1
    yyy = 2`],
	'parameters only': [{ parameters: true, assignments: false }, `func f(
    a   int,
    bbb string,
) {
    x := 1
    yyy = 2`],
	'assignments only': [{ parameters: false, assignments: true }, `func f(
    a int,
    bbb string,
) {
    x  := 1
    yyy = 2`],
	'both off': [{ parameters: false, assignments: false }, both],
};
for (const [name, [flags, expected]] of Object.entries(features)) {
	assert.strictEqual(render(both, 'go', flags), expected, name);
	console.log('ok - features:', name);
}

const properties = `    private int $a = 1;
    private string $bbbb = 2;`;
const propertyFeatures = {
	'parameters only': [{ parameters: true, assignments: false }, `    private int    $a = 1;
    private string $bbbb = 2;`],
	'assignments only': [{ parameters: false, assignments: true }, `    private int $a       = 1;
    private string $bbbb = 2;`],
};
for (const [name, [flags, expected]] of Object.entries(propertyFeatures)) {
	assert.strictEqual(render(properties, 'php', flags), expected, name);
	console.log('ok - property features:', name);
}
