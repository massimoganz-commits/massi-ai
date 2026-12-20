#!/usr/bin/env bash
# Installa gli strumenti che fanno consumare meno limite a Claude Code
# (PC Linux BigLinux/Manjaro, pacman). Lanciare come utente normale, non root:
#   bash strumenti/installa-risparmio.sh
# Stesse versioni provate sul telefono il 2026-12-20.
set -euo pipefail

CODEBURN_V=0.9.29      # npm codeburn            - github.com/getagentseal/codeburn
ANYDOC_V=0.2.5         # npm @firecrawl/anydoc   - github.com/firecrawl/anydoc
SERENA_V=2.1.0         # PyPI serena-agent       - github.com/oraios/serena
HEADROOM_V=0.46.0      # PyPI headroom-ai        - github.com/headroomlabs-ai/headroom

[ "$(id -u)" -ne 0 ] || { echo "Non lanciarlo come root: usa il tuo utente."; exit 1; }
command -v claude >/dev/null || { echo "Prima installa Claude Code (comando 'claude')."; exit 1; }

echo "== 1. Backup della configurazione di Claude Code"
bk="$HOME/claude-backup-$(date +%Y%m%d-%H%M%S).tar.gz"
tar czf "$bk" -C "$HOME" .claude $( [ -f "$HOME/.claude.json" ] && echo .claude.json ) 2>/dev/null || true
echo "   backup: $bk"

echo "== 2. Pacchetti di sistema (nodejs, npm, uv, git)"
sudo pacman -S --needed --noconfirm nodejs npm uv git

export PATH="$HOME/.local/bin:$PATH"
export UV_LINK_MODE=copy HEADROOM_TELEMETRY=off

echo "== 3. CodeBurn e AnyDoc (npm, nella cartella utente: niente sudo)"
npm install -g --prefix "$HOME/.local" "codeburn@$CODEBURN_V" "@firecrawl/anydoc@$ANYDOC_V"

echo "== 4. Serena e Headroom (uv tool, ambienti isolati)"
uv tool install --force --python 3.12 "serena-agent==$SERENA_V"
uv tool install --force --python 3.12 "headroom-ai[all]==$HEADROOM_V"

echo "== 5. Serena collegata a Claude Code (tutti i progetti)"
claude mcp remove --scope user serena >/dev/null 2>&1 || true
claude mcp add --scope user serena -- serena start-mcp-server --context claude-code --project-from-cwd

echo "== 6. Scorciatoie in ~/.bashrc"
if ! grep -q 'strumenti risparmio limite' "$HOME/.bashrc" 2>/dev/null; then
  cat >> "$HOME/.bashrc" <<'EOF'

# --- strumenti risparmio limite Claude Code ---
export PATH="$HOME/.local/bin:$PATH"
export HEADROOM_TELEMETRY=off          # Headroom: niente beacon anonimo
alias claude-cm='CLAUDE_CODE_EXPERIMENTAL_CODE_MODE=1 claude'   # Code Mode sperimentale
alias claude-hr='headroom wrap claude' # Claude con output/log compressi da Headroom
EOF
fi

echo "== 7. Prove"
ok=0; ko=0
prova() { if eval "$2" >/dev/null 2>&1; then echo "   OK  $1"; ok=$((ok+1)); else echo "   NO  $1"; ko=$((ko+1)); fi; }
tmp=$(mktemp -d); printf 'Nome,Euro\nPane,2\n' > "$tmp/t.csv"
prova "CodeBurn"       "codeburn --version"
prova "AnyDoc"         "anydoc '$tmp/t.csv' | grep -q Pane"
prova "Serena"         "serena --version"
prova "Serena in MCP"  "claude mcp get serena"
prova "Headroom"       "headroom --version"
prova "Code Mode (versione >= 2.1.323)" \
  "[ \"\$(printf '2.1.323\n%s\n' \"\$(claude --version | grep -o '[0-9.]*' | head -1)\" | sort -V | head -1)\" = 2.1.323 ]"
rm -rf "$tmp"
echo "Fatto: $ok OK, $ko NO. Apri un nuovo terminale, poi:"
echo "  codeburn            cosa consuma il limite"
echo "  anydoc file.docx    Word/Excel/PowerPoint in Markdown"
echo "  claude-hr           Claude con Headroom    |  claude-cm  Claude con Code Mode"
[ "$ko" -eq 0 ]
