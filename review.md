# Bugs fixed in v1

v1 was reviewed and repaired in September 2026, with later fixes in December. This page lists what was wrong and what still is.

## Fixed

| Problem | Now |
|---|---|
| An upload's file name could make the server write outside its folder, in two places | Files get a generated name |
| Saved OCR text was run as Python code with `eval()` | It is stored as JSON. `tools/convert_ocr_cache.py` converts old files |
| Temporary files were never deleted | They are deleted after each upload |
| Uploads had no size limit | 10 MB |
| File names were written to the log | Only the photo's digest is |
| `dataset/generic_name-extractor.py` did not work from the project folder | It does, and writes to `MRS/database/` |
| A connection that timed out was not treated as a failed connection | It is, as in the `requests` library |
| Scanning did not work after a fresh clone, because the models and the name list were missing | Both are in the repository |

`tests/test_uploads.py` and `tests/test_upload_endpoint.py` cover the upload rules. Eight of the endpoint tests failed on the code
as it was before.

To accept another image format, add its signature to `_SIGNATURES` in `utils/helper/uploads.py` and a case to the tests. A format
without a signature is refused.

## Not fixed

- The answer does not say how closely the name matched.
- There is no sign-in and no limit on how many photos are sent.

## Later changes

On 2026-12-25 v1 got v0's web page and Android app, so that only the server differs between the two versions. Its earlier page and
apps live on in [v2](https://github.com/medicinerecognitionsystem/MedicineRecognitionSystem-v2).
