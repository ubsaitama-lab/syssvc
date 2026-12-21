# REGIONS — Free Fire servers and this build

Memory rows are **region-agnostic**: class layout and offsets are identical across
Bangladesh, Brazil, India, MENA, LATAM, SEA and the other servers — the client binary is
one build. What changes per region is the matchmaking endpoint and validation policy,
which only matters to the packet half (spoofer, ban) shipped as client-side.

| region | matters for | notes |
|---|---|---|
| Bangladesh (BD) | packet features | no local offsets to change |
| Brazil (BR) | packet features | same client |
| India (IN) | packet features | same client |
| MENA | packet features | same client |
| NEA / SEA / LATAM | packet features | same client |

Tuning that DOES vary per server: detect rates, ban-wave frequency, ping validation.
None of that lives in the memory registry.
