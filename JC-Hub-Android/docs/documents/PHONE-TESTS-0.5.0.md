# JC Documents 0.5.0 — phone test pack

All data is synthetic, not personal. Unzip this archive in Android My Files and open the files in JC Documents. Use **Save copy** rather than overwriting your originals.

| File | Test | Expected |
|---|---|---|
| Sample-PDF.pdf | Search ORBIT, annotate page 1, fill sample_name on page 2, OCR page 3, redaction target, page export | 3 pages; original unchanged |
| Sample-protected.pdf | Open with password test123 | Document opens; incorrect password fails |
| Sample-book.epub | Open from JC Documents > E-books | 2 chapters, Contents, font sizing, resume chapter, TXT export |
| Sample-comic.cbz | Open from JC Documents > Comics | 2 pages in numeric order, page jump; original unchanged |
| Office-template.docx/.xlsx/.pptx | Edit sample text/cell/slide and save copies | Copies reopen; approximate layout only |
| Sample.md | Switch editor / preview | Heading, bold, checkboxes and fenced text |
| sample.py, sample.html, sample.svg | Open/modify source | Source editor; no script execution |
| sample.json | Format JSON then undo | Indented object; undo restores compact JSON |
| sample.xml, sample.svg | Validate XML | Well-formed message |
| sample.yaml, sample.toml, sample.ini | Edit and save copy | Text source mode |
| sample.bin | Navigate hex, jump to byte offset 1024 | Offset 00000400, raw copy identical |
| Sample-archive.zip | Browse entries; export individual file | 3 files |
| Page-01.png, Page-02.png | Rotate, crop, OCR, scan import | ORBIT 12345 visible |
| sample.csv | Modify a cell | CSV grid and edited copy |
| Sample.txt | Edit, Find, Save copy | Unicode remains intact |

## Google Drive test
1. Upload an Office template from this test pack to your own Google Drive or choose a non-sensitive exported document.
2. In JC Documents select Google Workspace > Docs / Sheets / Slides or Browse Drive or device.
3. Choose Drive in the Android picker if available. Open the copy.
4. Make a small edit, Save copy, choose Drive as destination if it supports saving.
5. Reopen the resulting copy in the appropriate Google or Office app. Confirm the original is unchanged.
6. Try Choose file to copy to copy an existing file to a new location (25 MB max). Cancel once and verify no new file is created.

Native Google documents must first be exported as Word/Excel/PowerPoint files. No direct sign-in or synchronization. Drive provider availability varies by device/account.

## Regression tests
- Narrow screen / larger font: labels remain legible; controls aligned.
- Open and close several files, cancel the picker, rotate phone, test unsaved edit prompt.
- Use the genuine Hub plugin entry and PDF Open with menu. No changes to Hub or other plugins.
- If reporting a bug, capture the file name, action, expected result and actual result. Do not include private files.
