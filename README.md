# Cookie Event Plugin for Minecraft 1.21.8

A Minecraft plugin for a cookie collection event where players can form teams and compete to collect the most cookies.

## Features

- **Team Management**: Players can create teams, join teams, and leave teams
- **Cookie Tracking**: Cookies in player inventories are automatically counted and added to team/player totals
- **Team Homes**: Team owners can set a team home, and all team members can teleport to it (with a 5-second delay)
- **Ghost Teams**: When all players leave a team, it becomes a "ghost team" that retains its cookie count but cannot be joined
- **Ownership Transfer**: When a team owner leaves, ownership automatically transfers to the next member

## Commands

### Team Commands (`/team` or `/t`)
- `/team create <name>` - Create a new team (you become the owner)
- `/team join <name>` - Join an existing team
- `/team leave` - Leave your current team
- `/team sethome` - Set the team home at your current location (owner only)
- `/team home` - Teleport to your team's home (5-second delay, cancelled if you move or take damage)
- `/team info` - Show information about your team

### Cookie Commands (`/cookie` or `/c`)
- `/cookie` - Show your cookie count (or your team's if you're in a team)
- `/cookie team` - Show the team cookie leaderboard
- `/cookie player` - Show player cookie information

## How It Works

1. **Cookie Collection**: When a player has cookies in their inventory (from crafting, trading, etc.), they are automatically counted and removed from the inventory
2. **Team Cookies**: If a player is in a team, their cookies are added to the team's total
3. **Individual Cookies**: If a player is not in a team, cookies are tracked individually
4. **Joining Teams**: When a player joins a team, their individual cookies are transferred to the team
5. **Leaving Teams**: When a player leaves a team, their cookie count is reset to 0

## Building

1. Make sure you have Maven installed
2. Run `mvn clean package` in the project directory
3. The compiled JAR will be in the `target` directory

## Installation

1. Place the compiled JAR file in your server's `plugins` folder
2. Restart your server
3. The plugin will create data files in `plugins/CookieEvent/`:
   - `teams.yml` - Team data
   - `cookies.yml` - Cookie counts

## Note

**Important**: Before building, you need to fix line 12 in `pom.xml`. Change `<n>CookieEvent</n>` to `<name>CookieEvent</name>`.

## Requirements

- Minecraft Server 1.21.8 (Paper/Spigot)
- Java 21

