"""Build the offline MAC prefix table from the IEEE public registry CSV files."""
import argparse
import csv
from pathlib import Path
import re

parser = argparse.ArgumentParser(description=__doc__)
parser.add_argument('csvs', type=Path, nargs=3)
parser.add_argument('--output', type=Path, required=True)
args = parser.parse_args()
records = {}
for path, length, minimum in zip(args.csvs, (6, 7, 9), (35_000, 5_000, 5_000)):
    entries = {}
    with path.open(newline='', encoding='utf-8-sig') as source:
        for row in csv.DictReader(source):
            prefix = row['Assignment'].strip().upper()
            name = ' '.join(row['Organization Name'].split())
            if re.fullmatch(r'[0-9A-F]{%s}' % length, prefix) and name:
                entries[prefix] = name
    if len(entries) < minimum:
        parser.error(f'{path}: incomplete table ({len(entries)} entries)')
    records.update(entries)
result = ''.join(f'{prefix}\t{name}\n' for prefix, name in sorted(records.items()))
tmp = args.output.with_suffix('.tmp')
tmp.write_text(result, encoding='utf-8')
tmp.replace(args.output)
print(f'{len(records)} prefixes')
