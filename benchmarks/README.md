# Can past co-edits recover other files in a later commit?

GitImpact recovered at least one hidden companion in its first five suggestions more often than a file popularity ranking on **three of five** repositories. Across the five projects, the mean Hit@5 was **49.99% versus 42.48%**. This is a gain of **7.50 percentage points** using unrounded values. GitImpact returned fewer suggestions overall, with a mean coverage of **73.82%**.

These results describe the co-change engine from [the initial CLI](../core/src/main/java/dev/gitimpact/core/CoChangeEngine.java) evaluated on December 29, 2026. They measure historical associations. A co-edit can be accidental, and an edit missing from a commit can be a genuine omission. No bug prevention rate can be inferred.

## Per-project results

The baseline ranks files by how many eligible training commits touched them. It has 100% coverage on all five projects. Delta is the difference in Hit@5 in percentage points. Each repository has equal weight in the last row.

| Repository | Hit@5 | Baseline | Delta | Recall@5 | Baseline recall | Coverage |
| --- | ---: | ---: | ---: | ---: | ---: | ---: |
| google/gson | 68.16% | 34.09% | +34.07 | 49.66% | 18.61% | 86.12% |
| pallets/flask | 15.53% | 40.91% | -25.39 | 5.87% | 19.26% | 39.16% |
| sindresorhus/ky | 68.15% | 75.23% | -7.09 | 38.45% | 39.28% | 87.37% |
| go-chi/chi | 50.73% | 33.15% | +17.58 | 46.39% | 21.65% | 70.98% |
| BurntSushi/ripgrep | 47.36% | 29.02% | +18.34 | 34.30% | 13.21% | 85.49% |
| **Mean** | **49.99%** | **42.48%** | **+7.50** | **34.93%** | **22.40%** | **73.82%** |

[Download the results and exact revisions](results.csv) · [Read the scoring code](../core/src/main/java/dev/gitimpact/core/HistoricalEvaluation.java) · [Check the hand-calculated tests](../core/src/test/java/dev/gitimpact/core/HistoricalEvaluationTest.java)

## Data and exclusions

| Repository at evaluation tip | Visited | Training | Held out | Multi-file test commits | Trials |
| --- | ---: | ---: | ---: | ---: | ---: |
| [google/gson](https://github.com/google/gson/tree/e44a74aa314719656369f5f6773fe0d358f8a8cd) | 1000 | 704 | 176 | 121 | 636 |
| [pallets/flask](https://github.com/pallets/flask/tree/49943b5a94413a530761350f04e896f76e8d620e) | 1000 | 184 | 46 | 19 | 68 |
| [sindresorhus/ky](https://github.com/sindresorhus/ky/tree/1feef4d0774c3704a5bf1e36f3c9f4e10367b72a) | 596 | 476 | 119 | 107 | 615 |
| [go-chi/chi](https://github.com/go-chi/chi/tree/7a71d40988a63728d8a700c0667325ed29fd3933) | 629 | 448 | 112 | 73 | 204 |
| [BurntSushi/ripgrep](https://github.com/BurntSushi/ripgrep/tree/496a9db8afade4e21334133af92fabff15f7cf4e) | 1000 | 743 | 186 | 56 | 234 |
| **Total** | **4,225** | **2,555** | **639** | **376** | **1,757** |

We chose five public projects with different histories and languages. Gson was already used for a pilot. We fixed the other four revisions before scoring them, kept the same settings throughout and retained all results. This is a convenience sample. It does not represent all repositories.

1. Read the newest 1,000 first-parent entries at most, without executing repository code. Apply the [same filtering rules as the CLI](../README.md#reading-the-evidence). Of 4,225 entries, 1,031 were roots, merges, oversized changes or left no eligible paths. The cap excludes older history on larger projects.
2. In ancestry order, freeze the oldest 80% of the remaining changes, rounded down, as training. Take the available file inventory from the final training commit. Both methods use only that inventory and those counts. Neither method learns from test commits.
3. Skip 263 single-file holdouts because there is no companion to find. For each other holdout, reveal one path and hide the others. Repeat for each path. Exclude the visible path from both rankings. GitImpact requires at least two historical co-edits. The control uses edit count with a lexical tie-break.
4. **Hit@5** counts whether a suggestion matches any hidden path. **Recall@5** is the share of hidden paths recovered. **Coverage** counts whether any suggestion was made. Unseen inputs and empty results stay in the denominators. Average trials within a commit first, then commits within each repository. A large commit therefore has the same weight as a two-file change.

## What to show in an interview

In [one held-out Gson commit](https://github.com/google/gson/commit/3c9abdeea9afd3a3d7a7f99658455ceb4a994029), the two paths were `README.md` and `Troubleshooting.md`. Starting with `Troubleshooting.md` recovered `README.md` at rank three. Starting with `README.md` missed `Troubleshooting.md` and ranked `pom.xml` first. A pair has the same joint count in either direction. Its denominator and the competing files change with the input.

Flask had only 19 multi-file test commits. The engine made suggestions in 39.16% of its weighted trials, limiting its possible hit rate. Ky also lost to popularity despite higher coverage. These cases show why both a baseline and a measure of abstention belong beside the headline score. Comparing the results to another tool that solves a different problem would not be meaningful.

## Reproduce

Use JDK 21, Maven 3.9 and Git. Run the following from a fresh GitImpact checkout. The public repositories are bare clones. If they are already present, skip the clone commands. The GitImpact command works offline when the objects are on disk. Append `--csv` to emit scores to eight decimal places. The first two columns of the checked-in CSV add the repository name and the number of visited first-parent entries.

```sh
mvn -B -ntp clean verify

git clone --quiet --bare --single-branch --no-tags https://github.com/google/gson.git .gitimpact-local/gson
java -jar cli/target/gitimpact.jar evaluate --repo .gitimpact-local/gson --revision e44a74aa314719656369f5f6773fe0d358f8a8cd

git clone --quiet --bare --single-branch --no-tags https://github.com/pallets/flask.git .gitimpact-local/flask.git
java -jar cli/target/gitimpact.jar evaluate --repo .gitimpact-local/flask.git --revision 49943b5a94413a530761350f04e896f76e8d620e

git clone --quiet --bare --single-branch --no-tags https://github.com/sindresorhus/ky.git .gitimpact-local/ky.git
java -jar cli/target/gitimpact.jar evaluate --repo .gitimpact-local/ky.git --revision 1feef4d0774c3704a5bf1e36f3c9f4e10367b72a

git clone --quiet --bare --single-branch --no-tags https://github.com/go-chi/chi.git .gitimpact-local/chi.git
java -jar cli/target/gitimpact.jar evaluate --repo .gitimpact-local/chi.git --revision 7a71d40988a63728d8a700c0667325ed29fd3933

git clone --quiet --bare --single-branch --no-tags https://github.com/BurntSushi/ripgrep.git .gitimpact-local/ripgrep.git
java -jar cli/target/gitimpact.jar evaluate --repo .gitimpact-local/ripgrep.git --revision 496a9db8afade4e21334133af92fabff15f7cf4e
```

On Windows use `mvn.cmd` for Maven. To check the number of entries visited, run `git -C <repository> rev-list --first-parent --max-count=1000 --count <revision>`. To verify a new engine version, rerun all projects at these same revisions and record changes in methodology separately. Do not tune thresholds on these holdouts and present them as unseen data.
