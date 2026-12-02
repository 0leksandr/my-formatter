# Source this file: keeps JDK, Gradle cache and temp files inside the project.
ROOT="$(cd "$(dirname "${BASH_SOURCE[0]:-$0}")" && pwd)"
export JAVA_HOME=/Applications/GoLand.app/Contents/jbr/Contents/Home
export GRADLE_USER_HOME="$ROOT/.gradle-home"
export TMPDIR="$ROOT/.tmp"
mkdir -p "$TMPDIR"
export JAVA_TOOL_OPTIONS="\"-Djava.io.tmpdir=$TMPDIR\""
export PATH="$JAVA_HOME/bin:$PATH"
