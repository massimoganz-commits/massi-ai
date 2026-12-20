#!/usr/bin/env bash
# Installa sul telefono gli stessi strumenti per Claude Code messi sul PC il 20/12/2026.
# Dove: Termux -> proot Ubuntu (proot-distro login ubuntu), con Claude Code già installato.
# Uso:  bash installa-strumenti-telefono.sh
# Uno alla volta: se uno non va, passa al successivo e alla fine dice cosa è andato.
#
# Installati:  Council of High Intelligence, Founder, Replica, claude-youtube (aggiornato)
# Scartati:    FastSH (solo Windows), Freefall (solo Mac), Claude BugHunter (non serve, pesante)

command -v claude >/dev/null || { echo "Manca Claude Code: entra prima in proot Ubuntu."; exit 1; }
command -v git    >/dev/null || { echo "Manca git: apt install -y git"; exit 1; }

# 1) backup della configurazione di Claude Code (senza password)
mkdir -p ~/backup-claude
B=~/backup-claude/claude-prima-strumenti-$(date +%Y-%m-%d_%H-%M).tar.gz
( cd ~ && tar -czf "$B" --exclude='.claude/.credentials.json' \
    --exclude='*/node_modules' --exclude='*/__pycache__' .claude .claude.json 2>/dev/null )
echo "Backup: $B"

OK=(); KO=()
prova() { # $1 = nome, resto = comando
  local nome="$1"; shift
  echo; echo "=== $nome ==="
  if "$@"; then OK+=("$nome"); else KO+=("$nome"); fi
}
plugin() { # $1 repo GitHub, $2 plugin@marketplace
  claude plugin marketplace add "https://github.com/$1.git" && claude plugin install "$2"
}
youtube() { # versione ufficiale aggiornata, al posto della vecchia copia
  local tmp; tmp=$(mktemp -d)
  git clone -q --depth 1 https://github.com/AgriciDaniel/claude-youtube.git "$tmp/r" || return 1
  rm -rf ~/.claude/skills/claude-youtube
  mkdir -p ~/.claude/skills && cp -r "$tmp/r/skills/claude-youtube" ~/.claude/skills/claude-youtube
  rm -rf "$tmp"
}

# 2) installazioni, una alla volta
prova "Council of High Intelligence (/council)" plugin 0xNyk/council-of-high-intelligence council@council-of-high-intelligence
prova "Founder (11 skill per testare un'idea)"  plugin Jakeschincariol/founder-skill founder-skill@founder-skill
prova "Replica (11 skill per rifare un'app)"    plugin Jakeschincariol/replica-skill replica-skill@replica-skill
prova "claude-youtube (analisi canale e video)" youtube

echo
echo "Installati: ${OK[*]:-nessuno}"
[ ${#KO[@]} -gt 0 ] && echo "NON riusciti: ${KO[*]}"
echo "Chiudi e riapri Claude Code. Prova: /council --duo <domanda>"
