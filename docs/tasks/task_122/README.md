# Task 122 - System back on image review saves the next photo without review (#1479)

## Bug

On image review, system back returned to capture. The next photo was then saved as a tree at once,
without image review.

## Cause

Image review had no `BackHandler`, so system back went to `NavDisplay`'s `onBack`, which pops the
screen but does not step `CaptureFlowNavigationController`'s index back. The index stayed on
image review, so the next `navForward` from capture went past the end of the flow and saved the
tree. Tree height (org flows) had the same gap: back from it left the index on tree height, so the
next approve on image review saved the tree without a height.

## Fix

- `TreeImageReviewScreen`: `BackHandler` sends `TreeImageReviewAction.NavigateBack`, the decline
  button's action (`navBackward`).
- `TreeHeightScreen`: `BackHandler` calls `navBackward`.

## Tests

- `TreeImageReviewScreenUiTest`, `TreeHeightScreenUiTest`: system back calls `navBackward`.
- Validating flow `e2e/flows/capture-back-on-review.yaml`.
