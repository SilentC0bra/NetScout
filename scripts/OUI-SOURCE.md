# Bundled MAC vendor table

NetScout matches addresses locally against the IEEE MA-L, MA-M and MA-S public registration lists, from longest prefix to shortest. Only the assignment prefix and organization name are packaged; no addresses are sent to a lookup server. Locally administered addresses are not mapped to a vendor.

Source: [IEEE Registration Authority public listings](https://standards.ieee.org/products-programs/regauth/). See the [IEEE public-listing distribution statement recorded by Debian](https://metadata.ftp-master.debian.org/changelogs/main/i/ieee-data/ieee-data_20240722_copyright).

To refresh, download the MA-L, MA-M and MA-S CSVs from the official page in that order and run `python3 scripts/update_oui.py oui.csv mam.csv oui36.csv --output app/src/main/assets/oui.txt`.
