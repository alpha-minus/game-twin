# Game Twin 1.4 storage acceptance checks

Use disposable media and synthetic games. Record OS, provider, build, volume, permissions, free space and timestamps. Before each case, inventory all paths, empty directories, sizes and SHA-256 digests on a separate machine. Compare after each action and cold start. Any change outside the intended files blocks release. Never test against the only copy of a library.

## Expected workflow

1. Add Game or Refresh offers app storage or a custom folder. App storage uses the app-specific GameTwin directory and Android removes it on uninstall. A new custom location uses GameTwin under the chosen parent. Keep a separate backup.
2. Select the launcher separately. For Cocoon select the folder containing assets/launch_debug.log. Refresh after launching another game. The last successful launch can yield a single game.
3. In Settings → Library Data & Sync → Library folder, choose a fresh parent. From app storage, Move copies library resources, preserves relative paths and saves a device snapshot. Game Twin reopens the resources and checks their bytes before retiring verified app-owned originals. Linked originals, unverified files and directories stay. Switching between custom locations copies files and keeps the source.
4. A recognized existing library offers Load. It opens that library without merging. Cancel to keep the current library active. Choose a fresh parent to move.
5. Reset removes library records after confirmation. The later Keep files choice preserves downloads. Delete files requests removal of verified, unshared resources. Neither action provides a way to undo the record reset.

## Device checks before release

Repeat on app storage, primary SAF and removable SD SAF with All Files access on and off. Include the oldest supported Android version and a recent scoped-storage device. Test an upgrade from 1.3 with a legacy games root.

| Scenario | Actions and required result |
|---|---|
| Separate volumes and repeated picks | Put 1,000+ synthetic games, hidden files, cover images and saves under Games on removable SD. Keep Cocoon on internal storage. Record two successful launches ending with an SD PSP game. Select Games three times and Cocoon twice. Try both repeated successful picks and a cancelled or denied attempt followed by retry. Refresh, rescan media and run Rescan storage three times. Force stop and reopen. Only the last launch should drive detection. Compare inventories including the launcher log after every step. |
| Parent and child | Pick Games twice, then reopen its existing GameTwin library. Confirm only the child receives new data. Try a regular file named GameTwin, read-only media and revoked grants. Fail safely. |
| Render before and after Move | Use a real multi-page PDF with outline and saved page, HTML with assets, MHT with images, text, EPUB, map, cover and grouped offline pages. Open each before Move, after restart in airplane mode, and after reboot with caches cleared. Inspect actual text, images, navigation, page, zoom and markers. Resolve links from a second vault. |
| File identity | Include spaces, #, %, Unicode, similar names, identical bytes in another folder and a replaced download with restored timestamp. Delete a tab, a group and one shared vault. The remaining vault opens. External originals and replacements survive. |
| Interruptions | Fill the destination, disconnect during copy, revoke access during snapshot publication, then kill the app during cleanup. Before commit the source must be intact. After commit the destination must be complete. Reconnect and verify before retrying. Partial copies can remain. |
| Conflict | Preseed one matching file and one differing file. Preserve both, stop on conflict, and retain the original library. Retry in a fresh destination. Loading another device snapshot must never trigger source cleanup. |
| Reset | Run cancellation, Keep files and Delete files on separate fresh fixtures. Compare inventories including empty directories, sibling libraries, unverified backups, ROMs and the launcher folder. Verify no reset action reimports an old backup automatically. |
| Writes after switching | Add a guide, save a new group page, edit a bookmark and save the library. Restart twice and check the new snapshot and all resources under the selected child. Remove the card, verify errors are visible, restore access and reopen. |

Robolectric covers storage logic and byte access with temporary files and a simulated provider. Real rendering, USB or SD faults, Android grant persistence and process death require the device checks above.

## If a folder appears empty

Stop writes to the test card. Record the last action, exact prompt or success message, selected folder, volume ID, free space and whether the system file manager can list the same path. Compare against the original inventory on a separate machine with read-only access. Preserve logs before uninstalling. Redact personal paths before sharing.

Cocoon reads the most recent successful launch. Media indexing covers supported local assets. Rescan storage checks registered library resources and can report no missing files even with an empty resource table. None of those results verifies the ROM inventory.
