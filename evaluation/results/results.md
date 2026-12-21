# Evaluation results

Read-only account: `spp_eval@127.0.0.1`. Test term: 10. At-risk outcome: final score < 50.0. Seed: 42.

## Regression

| Week | Model / baseline | MAE | RMSE | R² |
|---|---|---|---|---|
| 0 | Historical subject mean | 12.319 | 17.158 | 0.011 |
| 0 | Internal marks projected | 12.319 | 17.158 | 0.011 |
| 0 | Ridge | 3.820 | 4.703 | 0.926 |
| 0 | RandomForest | 2.948 | 3.673 | 0.955 |
| 4 | Historical subject mean | 12.319 | 17.158 | 0.011 |
| 4 | Internal marks projected | 4.939 | 8.912 | 0.733 |
| 4 | Ridge | 3.462 | 4.918 | 0.919 |
| 4 | RandomForest | 2.699 | 3.592 | 0.957 |
| 6 | Historical subject mean | 12.319 | 17.158 | 0.011 |
| 6 | Internal marks projected | 5.745 | 8.927 | 0.732 |
| 6 | Ridge | 3.059 | 3.977 | 0.947 |
| 6 | RandomForest | 2.571 | 3.371 | 0.962 |
| 8 | Historical subject mean | 12.319 | 17.158 | 0.011 |
| 8 | Internal marks projected | 2.825 | 4.009 | 0.946 |
| 8 | Ridge | 2.295 | 2.989 | 0.970 |
| 8 | RandomForest | 2.236 | 2.901 | 0.972 |
| 10 | Historical subject mean | 12.319 | 17.158 | 0.011 |
| 10 | Internal marks projected | 3.214 | 4.246 | 0.939 |
| 10 | Ridge | 2.214 | 2.869 | 0.972 |
| 10 | RandomForest | 2.195 | 2.838 | 0.973 |
| 12 | Historical subject mean | 12.319 | 17.158 | 0.011 |
| 12 | Internal marks projected | 2.526 | 3.424 | 0.961 |
| 12 | Ridge | 2.077 | 2.704 | 0.975 |
| 12 | RandomForest | 2.195 | 2.781 | 0.974 |

## Classification

| Week | Model | Precision | Recall | F1 | ROC-AUC | Threshold |
|---|---|---|---|---|---|---|
| 0 | LogisticRegression | 1.000 | 1.000 | 1.000 | 1.000 | 0.501 |
| 0 | RandomForest | 1.000 | 1.000 | 1.000 | 1.000 | 0.499 |
| 4 | LogisticRegression | 1.000 | 1.000 | 1.000 | 1.000 | 0.962 |
| 4 | RandomForest | 1.000 | 1.000 | 1.000 | 1.000 | 0.937 |
| 6 | LogisticRegression | 1.000 | 0.956 | 0.977 | 1.000 | 0.998 |
| 6 | RandomForest | 1.000 | 1.000 | 1.000 | 1.000 | 0.954 |
| 8 | LogisticRegression | 1.000 | 0.978 | 0.989 | 1.000 | 0.999 |
| 8 | RandomForest | 1.000 | 0.956 | 0.977 | 1.000 | 0.989 |
| 10 | LogisticRegression | 1.000 | 0.933 | 0.966 | 1.000 | 0.999 |
| 10 | RandomForest | 1.000 | 0.889 | 0.941 | 1.000 | 0.994 |
| 12 | LogisticRegression | 1.000 | 0.911 | 0.953 | 1.000 | 0.999 |
| 12 | RandomForest | 1.000 | 0.911 | 0.953 | 1.000 | 0.996 |

## Early warning

![Early warning](early-warning.png)
| Week | Selected model MAE | Selected model recall |
|---|---|---|
| 0 | 2.948 | 1.000 |
| 4 | 2.699 | 1.000 |
| 6 | 2.571 | 1.000 |
| 8 | 2.236 | 0.956 |
| 10 | 2.195 | 0.933 |
| 12 | 2.195 | 0.911 |

Median warning among flagged at-risk enrollments: **16.0 weeks** before week 16. Coverage: **100.0%** (45 / 45). Never-flagged cases are excluded from the median and included in coverage.

## Ablation

| Week | MAE with graph | MAE without graph | Recall with graph | Recall without graph |
|---|---|---|---|---|
| 0 | 2.948 | 3.131 | 1.000 | 1.000 |
| 4 | 2.699 | 2.718 | 1.000 | 1.000 |
| 6 | 2.571 | 2.584 | 1.000 | 0.978 |
| 8 | 2.236 | 2.240 | 0.956 | 0.867 |
| 10 | 2.195 | 2.194 | 0.933 | 0.911 |
| 12 | 2.195 | 2.198 | 0.911 | 0.911 |
![Ablation](ablation.png)

## Group error

| Week | Grouping | Value | N | MAE | RMSE |
|---|---|---|---|---|---|
| 0 | section | A | 150 | 2.932 | 3.671 |
| 0 | section | B | 150 | 2.963 | 3.674 |
| 0 | lateral_entry | False | 290 | 2.886 | 3.592 |
| 0 | lateral_entry | True | 10 | 4.727 | 5.529 |
| 4 | section | A | 150 | 2.890 | 3.780 |
| 4 | section | B | 150 | 2.509 | 3.394 |
| 4 | lateral_entry | False | 290 | 2.699 | 3.597 |
| 4 | lateral_entry | True | 10 | 2.708 | 3.453 |
| 6 | section | A | 150 | 2.965 | 3.787 |
| 6 | section | B | 150 | 2.178 | 2.895 |
| 6 | lateral_entry | False | 290 | 2.613 | 3.414 |
| 6 | lateral_entry | True | 10 | 1.362 | 1.701 |
| 8 | section | A | 150 | 2.407 | 3.060 |
| 8 | section | B | 150 | 2.065 | 2.733 |
| 8 | lateral_entry | False | 290 | 2.263 | 2.933 |
| 8 | lateral_entry | True | 10 | 1.450 | 1.715 |
| 10 | section | A | 150 | 2.421 | 3.015 |
| 10 | section | B | 150 | 1.969 | 2.648 |
| 10 | lateral_entry | False | 290 | 2.241 | 2.879 |
| 10 | lateral_entry | True | 10 | 0.875 | 1.091 |
| 12 | section | A | 150 | 2.451 | 2.941 |
| 12 | section | B | 150 | 1.939 | 2.612 |
| 12 | lateral_entry | False | 290 | 2.228 | 2.812 |
| 12 | lateral_entry | True | 10 | 1.237 | 1.658 |

## Confusion matrices

Rows: actual [not-at-risk, at-risk]; columns: predicted [not-at-risk, at-risk].
![Confusion matrices](confusion-matrices.png)

## Query benchmark

| Dataset | OLTP median ms | Warehouse median ms | Repetitions |
|---|---|---|---|
| 20 batches | 3.000 | 0.556 | 15 |

## Limitations

All people, engagement and outcomes are synthetic. The simulator encodes ability and prerequisite relationships, so strong accuracy or apparent graph benefits do not establish real-world validity. The newest completed term may contain a different semester mix from training. Group checks cover section and lateral entry only, with small samples; they are not a comprehensive fairness assessment. Validation recall is calibrated to at least 0.8; test recall can be lower. Score bands are empirical validation residual bands, not guaranteed individual coverage. Predictions must remain advisory.