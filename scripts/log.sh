#!/data/data/com.termux/files/usr/bin/bash
# scripts/log.sh — stream the stage1 tag from logcat (MT Manager Logcat works too)
logcat -s stage1:* *:S 2>/dev/null || logcat | grep -E 'stage1|door|matrix'
