# Medicine Recognition System v1

Take a photo of a medicine packet to see what the medicine is for and who should avoid it.

This is the second version. The server was rewritten with FastAPI and our own name matching. The web page
and the Android app, [MedRec](medrec/README.md), are the same as in [v0](https://github.com/medicinerecognitionsystem/MedicineRecognitionSystem-v0).

On our 143 test photos, v1 named every medicine correctly in 51 (36%), the same as v0.
[v2](https://github.com/medicinerecognitionsystem/MedicineRecognitionSystem-v2) raised that to 136 (95%). The [website](https://medicinerecognitionsystem.github.io) compares
all the versions. These figures are provisional,
because no person has checked the correct answers yet.

**This is not medical advice.** The program can misread a packet or pick the wrong name, and a wrong
answer looks just like a right one. The label information is for US products, which may differ from
yours. Always read the packet, and ask a pharmacist or doctor if you are unsure.

## Requirements

- **Python 3.10 to 3.13.** On 3.14 the installation fails with a long C++ error, because some of the
  libraries have no builds for it. If that happens, install 3.12, delete `.venv` and run setup again.
- **Git LFS**, for the EasyOCR models.
- An internet connection, for openFDA.
- Optional: a **C compiler** (`cl`, `gcc` or `clang`), which makes the name matching faster.
- For the Android app: **JDK 17 and the Android SDK**.

## Running it

```bash
git clone https://github.com/medicinerecognitionsystem/MedicineRecognitionSystem-v1
cd MedicineRecognitionSystem-v1

setup.bat          # Windows
./setup.sh         # Linux / macOS

python main.py     # then open http://localhost:8000
```

Manually, on any platform:

```bash
python -m venv .venv
source .venv/bin/activate            # Windows: .venv\Scripts\activate
pip install -r requirements.txt
python -m src.clevenshtein.build     # compile the C kernel; optional
python main.py
```

The first scan takes about half a minute, because the EasyOCR models have to load.

To see whether the C or the Python matching is in use:

```bash
python -c "from src.Levenshtein import backend_report; print(backend_report())"
```

### Data files

| Path | What it is | How to get it |
|---|---|---|
| `MRS/model/*.pth` | EasyOCR's models | In the repository through Git LFS, about 100 MB. If they are missing, run `git lfs pull` |
| `MRS/database/ndc_generic-names.txt` | The 22,261 names it searches | In the repository |
| `dataset/drug-ndc.json` | The FDA's NDC data, only needed to rebuild the name list | Download it as below |

### Rebuilding the name list

Download the NDC data from openFDA:

```bash
mkdir -p dataset MRS/database

# Prints the current download address. If it differs from the one below, use it.
curl -s https://api.fda.gov/download.json \
  | python -c "import json,sys; print(json.load(sys.stdin)['results']['drug']['ndc']['partitions'][0]['file'])"

curl -L -o dataset/drug-ndc.json.zip \
  https://download.open.fda.gov/drug/ndc/drug-ndc-0001-of-0001.json.zip
unzip -o dataset/drug-ndc.json.zip -d dataset/
mv dataset/drug-ndc-0001-of-0001.json dataset/drug-ndc.json
```

Then build the name list:

```bash
python dataset/generic_name-extractor.py   # -> MRS/database/ndc_generic-names.txt
python tools/expand_name_list.py           # adds paracetamol, adrenaline, ...
```

Run both scripts, in that order. The FDA list has only US names, and the second script adds
international ones such as paracetamol.

## How it works

```
POST /api/upload  (routes/api.py)
      |
      |  validate: extension, signature, size          utils/helper/uploads.py
      |  store under a generated name
      v
  OCR, cached by image digest                          utils/image_processor.py
      |
      v
  match text against the NDC name list                 utils/helper/drug_matcher.py
      |  custom Levenshtein, C kernel or pure Python    src/Levenshtein.py
      |  regional names resolved to their INN           src/synonym_resolver.py
      v
  look up the label                                    utils/helper/fda_client.py
      |  minimal urllib-based client                    src/http_client.py
      v
  JSON: genericName, purpose, do_not_use
```

We wrote three parts ourselves instead of using a library: the name matching (`thefuzz`), the database
layer (`SQLAlchemy`) and the HTTP client (`requests`). The details are in:

- [docs/levenshtein.md](docs/levenshtein.md): the edit distance code in Python and C, with benchmarks
- [docs/matching.md](docs/matching.md): how names are matched, and how regional names are handled
- [docs/internals.md](docs/internals.md): the database layer and the HTTP client

## Layout

```
main.py                  Application entry point
routes/                  HTTP endpoints
utils/                   Image processing and the drug pipeline
  helper/uploads.py      Upload validation and safe naming
src/                     Levenshtein, the C kernel, the HTTP client, synonyms
models/                  The medicine database
dataset/                 The NDC export, its extractor, and sample photographs
tools/                   One-off and maintenance scripts
tests/                   The test suite
docs/                    Design notes
static/                  The web page
medrec/                  MedRec, the Android app
MRS/                     Runtime data: models, media, cache, temp, database
```

## Testing

```bash
pytest                        # everything
pytest tests/test_uploads.py  # one file
```

The 433 tests need no network and no OCR models. The edit distance tests run twice, for the C code and
the Python code.

The web page has its own tests, which need Node 22 or later:

```bash
node --test tests/label.test.mjs
```

The files in `static/` are the same as v0's, except that `home.html` has no Django tags. The app differs only
in its README. If you change them here, copy the change to v0.

## Security

- **File names:** an upload is stored under a generated name, never the one that was sent, so it cannot be
  written outside its folder.
- **File types:** both the extension and the first bytes of the file must match an allowed image format.
- **OCR cache:** it holds JSON. Older versions stored Python code there and ran it with `eval()`. If you have
  such a cache, convert it once with `tools/convert_ocr_cache.py`.

`tests/test_uploads.py` and `tests/test_upload_endpoint.py` cover the upload rules.

## Known gaps

- **The answer does not say how sure it is.** The matching knows how close a name was, but neither the API nor
  the page shows it.
- **There is no sign-in and no rate limit,** and each scan takes a lot of processing.
- **When openFDA is down, a scan can take ten seconds longer.** The medicine is shown with "No label
  details". The API gives the reason in `medicines[].labelStatus`, but the page and the app do not show it.
- **A score of exactly 75 is rejected,** because a match must be above the threshold.

## License

Free for personal, non-commercial use. You may use, study and modify the software for
yourself. You may not use it commercially, or share or publish it, modified or not. The full
terms are in [LICENSE](LICENSE).

## Contributors

- Manish Majhi
