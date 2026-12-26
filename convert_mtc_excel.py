#!/usr/bin/env python3
"""
Convierte los archivos Excel oficiales (.xlsx) del MTC Perú
(Numeración Móvil, Fija y Red Inteligente) en el archivo JSON
`mtc_authorized_ranges.json` consumido por la app Android.

Uso:
    pip install openpyxl
    python convert_mtc_excel.py \
        --movil numeracion_movil.xlsx \
        --fija numeracion_fija.xlsx \
        --red-inteligente numeracion_red_inteligente.xlsx \
        --output app/src/main/res/raw/mtc_authorized_ranges.json
"""

import argparse
import datetime
import json
import re
from pathlib import Path

try:
    import openpyxl
except ImportError as exc:
    raise SystemExit(
        "Falta la dependencia 'openpyxl'. Instálala con: pip install openpyxl"
    ) from exc


DEFAULT_EMERGENCY_NUMBERS = [
    "105", "106", "110", "115", "116", "117", "118", "123", "911"
]


def extract_prefixes_from_xlsx(
    xlsx_path: Path,
    min_len: int,
    max_len: int,
    allowed_starts: tuple[str, ...] | None = None,
) -> list[str]:
    """
    Recorre todas las hojas del libro Excel buscando columnas/celdas con
    prefijos o bloques numéricos asignados y retorna una lista ordenada sin duplicados.
    """
    wb = openpyxl.load_workbook(xlsx_path, read_only=True, data_only=True)
    prefixes: set[str] = set()

    for sheet in wb.worksheets:
        for row in sheet.iter_rows(values_only=True):
            for cell in row:
                if cell is None:
                    continue
                text = str(cell).strip()
                # Extraer secuencias numéricas limpias (ej. "9", "01", "54", "0800", "9876")
                for token in re.findall(r"\b\d+\b", text):
                    if not (min_len <= len(token) <= max_len):
                        continue
                    if allowed_starts and not token.startswith(allowed_starts):
                        continue
                    prefixes.add(token)

    wb.close()
    return sorted(prefixes)


def main() -> None:
    parser = argparse.ArgumentParser(
        description="Genera mtc_authorized_ranges.json desde los Excel del MTC."
    )
    parser.add_argument("--movil", type=Path, required=True, help="Excel de Numeración Móvil")
    parser.add_argument("--fija", type=Path, required=True, help="Excel de Numeración Fija")
    parser.add_argument(
        "--red-inteligente",
        type=Path,
        required=True,
        help="Excel de Numeración para Facilidades de Red Inteligente",
    )
    parser.add_argument(
        "--version",
        default=datetime.date.today().isoformat(),
        help="Versión del JSON (por defecto fecha actual YYYY-MM-DD)",
    )
    parser.add_argument(
        "--output",
        type=Path,
        default=Path("app/src/main/res/raw/mtc_authorized_ranges.json"),
        help="Ruta del JSON de salida",
    )
    args = parser.parse_args()

    mobile_prefixes = extract_prefixes_from_xlsx(
        args.movil, min_len=1, max_len=4, allowed_starts=("9",)
    ) or ["9"]

    fixed_prefixes = extract_prefixes_from_xlsx(
        args.fija, min_len=1, max_len=3
    )

    intelligent_prefixes = extract_prefixes_from_xlsx(
        args.red_inteligente, min_len=4, max_len=5, allowed_starts=("0800", "0801", "0802")
    ) or ["0800", "0801", "0802"]

    payload = {
        "version": args.version,
        "description": "Prefijos autorizados de numeración en Perú (MTC)",
        "mobile_prefixes": mobile_prefixes,
        "fixed_prefixes": fixed_prefixes,
        "intelligent_network_prefixes": intelligent_prefixes,
        "emergency_numbers": DEFAULT_EMERGENCY_NUMBERS,
    }

    args.output.parent.mkdir(parents=True, exist_ok=True)
    args.output.write_text(
        json.dumps(payload, indent=2, ensure_ascii=False) + "\n",
        encoding="utf-8",
    )
    print(f"Generado {args.output} (versión {args.version})")
    print(
        f"  Móvil: {len(mobile_prefixes)} | Fija: {len(fixed_prefixes)} | Red Int.: {len(intelligent_prefixes)}"
    )


if __name__ == "__main__":
    main()
