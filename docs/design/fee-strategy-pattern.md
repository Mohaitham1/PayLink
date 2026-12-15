# Fee Calculation — Strategy Pattern

## Overview
PayLink uses the Strategy Design Pattern to calculate bill payment fees using different fee calculation algorithms.

## FeeStrategy
`FeeStrategy` is the common interface implemented by all fee calculation strategies.

It defines:

`Money calculate(Money billAmount)`

## Fee Strategies

- **FixedFeeStrategy:** Applies a fixed fee regardless of the bill amount.
- **PercentageFeeStrategy:** Calculates a percentage of the bill amount, with a minimum fee.
- **TieredFeeStrategy:** Selects a fee based on whether the bill amount is within or above a configured threshold.

## FeeCalculator
`FeeCalculator` loads the active fee configuration for a biller service and selects the appropriate strategy based on its configured type.

It supports:
- `FIXED`
- `PERCENTAGE`
- `TIERED`

## Promotions
Before applying the selected strategy, `FeeCalculator` checks for an active promotion belonging to the biller.

If a valid promotion exists, the fee is waived and the calculated fee is zero.

Promotion validity uses the `Africa/Cairo` timezone and includes both the start and end dates.

## Benefits
- Each fee calculation algorithm is isolated.
- New strategies can be added without changing the existing strategy implementations.
- Fee calculation logic remains centralized in `FeeCalculator`.