# DonutCore

DonutSMP-style economy plugin for Paper 1.21.x (Java 21).

## Build
    mvn clean package
Jar appears at `target/DonutCore.jar`. Drop it in your server's `plugins/` folder.

## Commands
| Command | What it does |
|---|---|
| /bal [player] | Check balance |
| /pay <player> <amt> | Pay (supports 1.5k, 2m, 3b) |
| /baltop | Top 10 richest |
| /sell hand / all | Sell items using config prices |
| /worth | Price of held item |
| /shards | Check shards (1 per 10 min online) |
| /rtp | Random teleport |
| /dc reload / givemoney / giveshards | Admin (donutcore.admin) |

Edit `plugins/DonutCore/config.yml` for prices, RTP range, kill rewards, scoreboard title and IP.
