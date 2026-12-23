# JC Documents archive testing | 0.6.0
All files are small synthetic fixtures. Extract this outer test pack first (with Samsung My Files or JC Documents), then open individual archives in JC Documents.
- Visual-Sample.zip — folders, colorful file-type icons, short names, nested paths, image preview, selectable text, empty folder. Select Documents, extract selected, verify only that folder and its files are present. Extract all separately.
- Large-2501-files.zip — 2,501 source-like text files in project/src, plus README and empty directory. Open project > src, search f2500, select one, extract it; verify the exact text. Open the actual JC Documents source ZIP too.
- Sample.rar — RAR4 store, contains notes/readme.txt and notes/sample.json.
- Sample-RAR5.rar — RAR5 store, contains helloworld.txt; from libarchive's public test suite (see libarchive-COPYING.txt).
- Sample.7z — 7-Zip; the same two notes files as Sample.rar.
- Sample.tar.gz — same two notes files.
- Sample.txt.gz / bz2 / xz — single compressed text file; extracted name Sample.txt.
- Unsafe-Paths-Test.zip — deliberately unsafe traversal and absolute names; do not extract with an untrusted app. JC Documents must skip or refuse the unsafe names; only safe/readme.txt may be saved.

## Acceptance checklist
1. Try opening archive from JC Documents and from Samsung My Files > Open with.
2. Check folder breadcrumbs, icons, selection, sorting, search and narrow-screen labels.
3. Tap a text file and an image in Visual-Sample.zip for preview. Long press a folder to select it recursively.
4. Test Extract selected, choose a destination folder and confirm preserved hierarchy. Test Extract all. Existing files should not change.
5. Cancel the picker and cancel an in-progress extraction; completed files may remain in a new extraction folder. Partial current file should be removed if the provider permits.
6. Open RAR, RAR5, 7z, TAR.GZ and single compressed samples. Verify the file content after extraction.
7. If there's a crash, tell me the format, size, whether it was password-protected and the exact error. Don't send personal documents.

The Android JNI runtime and Samsung storage provider are not verified in this desktop build environment. No encrypted or multi-volume archive support is claimed.
