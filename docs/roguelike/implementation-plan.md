# Roguelike Mode — Implementation Plan

## Goal

Add an optional single-player roguelike mode to TripleA while preserving every existing game mode and the behaviour of existing maps. The first supported scenario is the existing World War II map/scenario; the mode must not replace or fork its map data.

## Agreed gameplay rules

- The player chooses one starting country. All other countries become allied against that country for the run.
- Only the selected country earns progression. AI-controlled countries never gain XP.
- Progression is national and keyed by unit type, not individual unit. Newly purchased units inherit the current national unit-type bonuses.
- Attack and defence XP are tracked separately for every unit type.
- Every 100 casualty-value points credited in a role grants +1 to that unit type's corresponding combat stat. Preserve fractional XP and continue recording it after the upgrade reaches level 6, but cap effective attack and defence upgrade levels at 6. No unit type can receive a seventh progression bonus.
- Progress is permanent across runs and stored independently for each starting country. Losing a battle or run does not erase XP.
- Award XP as each firing group's casualties are confirmed, between combat phases/rounds. Do not wait until the battle ends.
- Award XP even if the player's firing units are destroyed in that battle or the player ultimately loses.
- Credit only unit types in the firing group that actually fired in that phase. Do not credit units that merely participated in the wider battle.
- When individual kill attribution is unavailable, split the casualty value evenly across the distinct eligible firing unit types. Preserve fractional remainder in the XP ledger. For example, a 15-point casualty value caused by infantry and artillery gives 7.5 to each type.
- AA fire is credited according to whether it is offensive or defensive. Naval bombardment is attack XP.
- Campaign records should track starting country, lives used, selected-country turns completed across all attempts, peak upgrades and casualties inflicted. Life outcome counts (wins/losses) are now persisted once per run; time played may be added if it can be measured reliably.

## Engine findings

### Combat attribution point

The current combat implementation is step-based. FireRoundStepsFactory creates a RollDiceStep, SelectCasualties, and MarkCasualties for each FiringGroup. MarkCasualties.execute() has both the actual FiringGroup and its selected CasualtyDetails, and marks those casualties before the next firing group proceeds.

This is the correct integration boundary for phase-local XP awards. It preserves the distinction between AA, bombardment, first strike, air and general fire, and naturally awards XP before the wider battle finishes. The award must be applied exactly once per confirmed casualty-selection event.

### Casualty valuation

Use TripleA's existing TuvCostsCalculator as the initial source of casualty value rather than counting unit pieces or inventing a second valuation system. It resolves a per-player unit value from production rules, uses XML TUV overrides where supplied, and accounts for consumed units. The current award path values each destroyed unit using its owner's schedule; the calculator caches each owner schedule within the award. Tests still need to cover units that are not directly purchasable and units with XML TUV.

### Progression ownership and persistence

Do not put roguelike progression on individual Unit objects: that would fail the national unit-type rule and would not naturally affect newly purchased units. Do not put permanent meta-progression only in the ordinary game save: it must survive a lost run and be shared by all units of the same type in future runs.

The planned separation is:
1. A run-scoped rules adapter that exposes the selected country's attack/defence bonuses to combat calculations.
2. A profile store outside ordinary game saves, keyed by starting country, holding fractional XP, levels and campaign statistics.
3. A persisted run UUID plus a stable battle/round/side/firing-group award key so replay/reload cannot credit the same event twice.

Existing save-game compatibility is a hard constraint. Avoid changing serialized fields on existing GameDataComponent classes unless there is a compelling migration plan and compatibility tests.

## Current implementation status

- Added the country profile model with cumulative attack/defence XP per unit type and 100-point level thresholds.
- Added versioned profile persistence under the user's TripleA data folder, written through a temporary file and atomic replacement where supported.
- Added a run-state snapshot in game properties, keeping permanent meta-progression separate from the ordinary save while preserving that run's active bonuses on save/load. The run service returns engine `Change` objects rather than mutating `GameData` directly.
- Applied the run snapshot to `UnitAttachment` attack and defence calculations; the selected country receives bonuses by unit type, while all other players and unlisted types receive none.
- Added a run-start change builder that sets the selected country at war with every other player and allies the other players with one another; the caller applies the composite change through `DelegateBridge`.
- Added a casualty award service at `MarkCasualties`. It values destroyed units by their owner's TUV schedule, splits value over distinct firing unit types, and persists the award immediately with a duplicate-event guard.
- Added profile persistence, fractional XP allocation, idempotent completed-turn and life-outcome tracking, and run-state tests. Tests have not yet been executed; no CI result is available yet.

A roguelike checkbox and starting-country selector are now available in local game setup. When enabled, the selected country is assigned to the human and every other visible country is assigned to the Hard AI; hidden map players retain their configured type. The local launcher installs the run before game startup. The run-start change rebuilds both relationship and statistics alliances, clears map-specific victory triggers, and disables map victory switches. While a roguelike snapshot is active, EndRoundDelegate bypasses all map-specific victory checks and uses a roguelike elimination rule instead: the selected country loses only after it has no territories and no surviving units anywhere; it wins only after every opponent has no territories and no surviving units. Completed selected-country turns are recorded in the permanent profile once per run and round, including turns where the country cannot collect income; replaying the end-turn delegate does not double-count. Win/loss outcomes are recorded once when the elimination condition ends a run. A country profile summary is shown in local roguelike setup (lives used, wins/losses, turns, casualty value and highest upgrade). During an active run, **Game → Roguelike Progression** opens a profile view with attack/defence XP and levels per unit type plus campaign totals. The final elimination/victory notification now includes the campaign record and per-type progression. These UI paths are implemented but still require an actual launched-game check.

## Implementation sequence

1. Complete and validate the local setup mode entry point and starting-country selection without changing standard game setup.
2. Add profile model and durable, atomic profile persistence, keyed by country.
3. Add a run-scoped combat-stat modifier that applies only to the selected country and all its units of the matching type, including purchased units.
4. Award attack/defence XP from the confirmed firing-group casualty step, with exact phase attribution, TUV valuation, fractional remainder and duplicate protection.
5. Add tests for AA, bombardment, mixed firing groups, units destroyed in the same battle, reload/replay safety, and ordinary-mode non-interference.
6. Add the in-run progression view and final campaign summary; exercise both in a complete playable run.

## Non-goals for the foundation

- Do not change default TripleA scenarios or maps.
- Do not award XP to AI opponents.
- Do not award XP by individual unit identity.
- Cap attack and defence progression levels at 6; retain XP totals and fractional remainder for the campaign record.
- Do not change network remote APIs for this single-player feature.