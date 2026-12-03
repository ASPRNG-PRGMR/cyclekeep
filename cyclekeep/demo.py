"""Synthetic records for interface exploration. No user records are stored here."""

from datetime import date, timedelta


def demo_data(today: date | None = None) -> dict:
    today = today or date.today()
    cycle_start = today - timedelta(days=11)
    records = []
    # Three fictional cycles, deliberately varied rather than universally 28 days.
    for cycle_offset, duration in [(57, 5), (29, 4), (0, 5)]:
        start = cycle_start - timedelta(days=cycle_offset)
        for day in range(duration):
            records.append({
                "date": (start + timedelta(days=day)).isoformat(),
                "flow": "light" if day in (0, duration - 1) else "medium",
                "symptoms": ["Cramps"] if day == 1 else [],
                "note": "A quiet evening and a warm drink." if cycle_offset == 0 and day == 1 else "",
                "source": "phone",
            })
    return {
        "demo": True,
        "schema_version": 1,
        "today": today.isoformat(),
        "cycle_start": cycle_start.isoformat(),
        "records": sorted(records, key=lambda record: record["date"]),
    }
