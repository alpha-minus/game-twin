# Auto Detect

Open **Settings → Auto Game Detection → Auto Detect**. With play history unset, **Detect last played game** in the Library starts the same scan. Game Twin checks saved folders first, then readable storage for ES-DE, Cocoon, NeoStation and RetroArch. The scan connects every usable source in one pass.

| When | What appears | Actions |
| --- | --- | --- |
| Android storage access is off | **Find play history on this device** · Allow All files access in Android settings so Game Twin can find launcher logs and RetroArch history on internal storage and SD cards. Game Twin reads these files to identify games. | **Open Android settings**, **Continue without access** |
| A scan is running | **Checking for play history…** · Checking saved folders and readable storage. | **Cancel** |
| One or more sources connect | **Auto Detect is ready** · Launch a game from a connected source. A source may be **Connected**, **Waiting for first launch**, **Needs attention**, or **Unavailable**. A clear historical result appears as **Last played**. | **Done**, source rows |
| Sources connect but history conflicts | **Auto Detect is ready** · Launch a game to confirm which title to use. | **Done**, source rows |
| The scan fails | **Couldn’t check play history** · Check storage access and try again. | **Scan again**, **Cancel**, source rows |
| Nothing connects | **No play history found** · Launch a game from ES-DE, Cocoon, NeoStation, or RetroArch, then scan again. Check ES-DE Debug Mode if its log is missing. | **Scan again**, **Cancel**, source rows |
| A rescan succeeds in part | **Auto Detect is ready** · Connected sources stay usable. The status beside each source explains the next step. | **Done**, source rows |

Tap any **Unavailable** or **Needs attention** local source row, or focus it with the D-pad and press **A** or **Select**. Choose the folder for that source in Android’s picker. Game Twin checks it and refreshes the results without leaving Auto Detect. The same rows work in Settings. A connected row shows the folder in device terms, such as **Internal storage/ES-DE** or **SD card (AB12-CD34)/RetroArch**. Cancelling leaves the current selection unchanged.

A readable source can connect before its first qualifying launch. After the initial scan the status stays in Settings. A fresh launch follows the existing vault opening and creation preferences. A missing file, inconclusive history, or cancelled scan leaves the current vault in place. Continuing without access uses readable folders and any configured Achievements connection. Select a connected or waiting source to **Change folder**.

## Demo sequence

1. Tap **Auto Detect** and allow storage access. Review the connected sources and the optional **Last played** line.
2. Launch from a connected frontend and return to the Game Twin Library. Repeat with another connected frontend. With **Show Last Played on Launch** enabled, check that the corresponding vault opens.
3. Disable storage access and run a scan. Choose **Continue without access**. Verify that readable saved folders can still connect and that each local source opens the folder picker directly.
4. Scan with a readable but empty RetroArch playlist. Verify **Waiting for first launch**, then launch a game and check the new result.

## Export a diagnostic log

On the device where detection fails, run Auto Detect, launch a game, and return to Game Twin. Open **Settings → About → Export Auto Detect log** and save the text file. It records recent source reads, watcher changes, matching decisions, and device and app versions. ROM names, paths, account details, and raw launcher logs stay out of the report.

## Detection limits

- Automatic mode keeps the previous manual source and folder grants. Discovered locations store the exact relative filename. The scan checks saved folders before probing common locations and searching readable mounted volumes. It monitors multiple readable copies from automatic discovery. A folder picked explicitly stays preferred.
- The direct storage search visits up to 250 directories and inspects up to 2,500 entries per volume, to four levels deep. It skips common ROM and media folders, Android private storage, backups, and symlinks. Log reads use the last 4 MiB. RetroArch histories above 4 MiB require attention.
- Full scans happen on request. The watcher checks saved locations, and opening Game Twin revalidates them. Scanning when no sources connect leaves the prior mode selected.
- Game Twin compares timestamps written inside ES-DE, Cocoon, and NeoStation history. The newest dated launch wins when an undated RetroArch entry disagrees. Equal timestamps for different games still require another launch.
- RetroArch lists games in play order without timestamps. Game Twin can use its playlist head when it is the only result, or when the playlist content shows a newly added game. Reordering known entries alone leaves the current vault in place.
- When Settings is open, a newly detected launch is applied when you return to the Library. With **Show Last Played on Launch** enabled, opening the fold panel checks connected local sources and offers **Switch** or **Stay** when it finds a different game. The Library and fold panel show the full cover with a short fade and achievement progress when the vault has a linked game.

## NeoStation on Android

Run **Auto Detect** and select the **NeoStation** row marked **Choose folder**. In the system picker, open NeoStation from the sidebar and grant access to the folder containing `data.sqlite`. A custom shared user-data folder also works. Game Twin remembers read access and rescans. All files access alone cannot reach the default folder under Android/data.

Auto Detect watches both the database and its write-ahead log. It copies them to private cache, retries once if their metadata changes, reads the latest ROM and removes the temporary files. It needs space for both files plus 16 MiB and accepts databases up to 512 MiB and WAL files up to 64 MiB. NeoStation is an automatic source only. Its history supplies no emulator launch intent. A NeoStation document path and a RetroArch file path can identify the same ROM. Game Twin can use NeoStation’s RetroAchievements ID or an exact, unique catalog title on the same console to link a vault.

To check on a handheld, scan before the first launch, launch a ROM while NeoStation stays open, then switch to another ROM. Confirm each title appears once, including before NeoStation closes. Let playtime update and check that the vault does not reopen. Restart Game Twin to verify the grant survives. A recently synced game can resemble a launch. A same-ROM relaunch can still be missed if it happens between polls without a clear gap in recorded playtime.
