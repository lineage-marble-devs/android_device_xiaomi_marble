Copyright (C) 2023-2024 The LineageOS Project

Device configuration for POCO F5 / Xiaomi Redmi Note 12 Turbo
=============================================================

The POCO F5 / Xiaomi Redmi Note 12 Turbo (codenamed _"marble"_) is an upper mid-range smartphone from Xiaomi.

It was released in China in March 2023 and globally in May 2023.

## Device specifications

Basic   | Spec Sheet
-------:|:-------------------------
Platform | Snapdragon® 7+ Gen 2 (SM7475)
RAM & Storage | 8GB/256GB, 12GB/256GB, 12GB/512GB, 16GB/1024GB (LPDDR5 RAM, UFS 3.1 storage)
Shipped Android Version | 13
Battery | Non-removable, 5000 mAh
Display | 6.67″, 120Hz, 2400x1080 (395 ppi)
Rear camera | 64MP wide angle, 8MP ultra wide-angle, 2MP macro
Front camera | 16MP in-display

## Device picture

![POCO F5](https://i02.appmifile.com/173_operator_sg/20/04/2023/27b9038f6166371bea81e9b5aad9a66a.png "POCO F5 in black, white and blue")

## Updating proprietary files

Sync `vendor/xiaomi/marble` (including Git LFS) first. Run the following
commands from this directory. The extractor reuses pinned blobs from the
synced vendor tree and reads unpinned files from the marble ROM.

```sh
# Update marble blobs and firmware from a full OTA.
./extract-files.py /path/to/marble.zip

# Keep the current radio images if the extracted dump lacks firmware.
./extract-files.py --skip-firmware /path/to/marble-dump

# Regenerate vendor build files without extracting blobs.
./setup-makefiles.py
```

`proprietary-files.txt` records the source of each pinned section. To update
only the diting blobs, restrict the hash update to the diting sections.
After checking the changes, update their ROM version in the section headers.

```sh
./extract-files.py --skip-firmware -k -s '* - from diting *' /path/to/diting.zip
```

Running `-k` without a section would replace pins from other devices.
Keep marble firmware in `proprietary-firmware.txt`.
