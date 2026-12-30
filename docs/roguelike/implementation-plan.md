# Roguelike Mode — Implementation Plan

## Goal

Add an optional single-player roguelike mode to TripleA while preserving every existing game mode and the behaviour of existing maps. The first supported scenario is the existing World War II map/scenario; the mode must not replace or fork its map data.

## Agreed gameplay rules

- The player chooses one starting country. All other countries become allied against that country for the run.
- Only the selected country earns progression. AI-controlled countries never gain XP.
- Progression is national and keyed by unit type, not individual unit. Newly purchased units inherit the current national unit-type bonuses.
- Attack and defence XP are tracked separately for every unit type.
- Every 100 casualty-value points credited in a role grants +1 to that unit type's corresponding combat stat. Subtract 100 per level and preserve any remainder. No cap in the initial version.
- Progress is permanent across runs and stored independently for each starting country. Losing a battle or run does not erase XP.
- Award XP as each firing group's casualties are confirmed, between combat phases/rounds. Do not wait until the battle ends.
- Award XP even if the player's firing units are destroyed in that battle or the player ultimately loses.
- Credit only unit types in the firing group that actually fired in that phase. Do not credit units that merely participated in the wider battle.
- When individual kill attribution is unavailable, split the casualty value evenly across the distinct eligible firing unit types. Preserve fractional remainder in the XP ledger. For example, a 15-point casualty value caused by infantry and artillery gives 7.5 to each type.
- AA fire is credited according to whether it is offensive or defensive. Naval bombardment is attack XP.
- Campaign records should track starting country, lives, total turns, peak upgrades and casualties inflicted. Time played may be added if it can be measured reliably.

## Engine findings

### Combat attribution point

The current combat implementation is step-based. FireRoundStepsFactory creates a RollDiceStep, SelectCasualties, and MarkCasualties for each FiringGroup. MarkCasualties.execute() has both the actual FiringGroup and its selected CasualtyDetails, and marks those casualties before the next firing group proceeds.

This is the correct integration boundary for phase-local XP awards. It preserves the distinction between AA, bombardment, first strike, air and general fire, and naturally awards XP before the wider battle finishes. The award must be applied exactly once per confirmed casualty-selection event.

### Casualty valuation

Use TripleA's existing TuvCostsCalculator as the initial source of casualty value rather than counting unit pieces or inventing a second valuation system. It resolves a per-player unit value from production rules, uses XML TUV overrides where supplied, and accounts for consumed units. The implementation must explicitly decide which player's valuation is used for casualties and cache the result per game/player. Tests must cover units that are not directly purchasable and units with XML TUV.

### Progression ownership and persistence

Do not put roguelike progression on individual Unit objects: that would fail the national unit-type rule and would not naturally affect newly purchased units. Do not put permanent meta-progression only in the ordinary game save: it must survive a lost run and be shared by all units of the same type in future runs.

The planned separation is:
1. A run-scoped rules adapter that exposes the selected country's attack/defence bonuses to combat calculations.
2. A profile store outside ordinary game saves, keyed by starting country, holding fractional XP, levels and campaign statistics.
3. A run identifier and monotonically increasing casualty-award identifier so replay/reload cannot credit the same event twice.

Existing save-game compatibility is a hard constraint. Avoid changing serialized fields on existing GameDataComponent classes unless there is a compelling migration plan and compatibility tests.

## Implementation sequence

1. Add the isolated roguelike mode entry point and starting-country selection without changing standard game setup.
2. Add profile model and durable, atomic profile persistence, keyed by country.
3. Add a run-scoped combat-stat modifier that applies only to the selected country and all its units of the matching type, including purchased units.
4. Award attack/defence XP from the confirmed firing-group casualty step, with exact phase attribution, TUV valuation, fractional remainder and duplicate protection.
5. Add tests for AA, bombardment, mixed firing groups, units destroyed in the same battle, reload/replay safety, and ordinary-mode non-interference.
6. Add run/life/campaign summary and a focused UI for progression.

## Non-goals for the foundation

- Do not change default TripleA scenarios or maps.
- Do not award XP to AI opponents.
- Do not award XP by individual unit identity.
- Do not add an XP ceiling in the first implementation.
- Do not change network remote APIs for this single-player feature.