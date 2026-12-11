import os
import re
import sys

README_PATH = "README.md"
WIDGETS_DIR = "widgets"
PREVIEWS_DIR = "docs/previews"

def get_widget_count():
    """Counts the number of .kwgt files in the widgets directory."""
    return len([file for file in os.listdir(WIDGETS_DIR) if file.endswith(".kwgt")])

def update_widget_count():
    """Updates the widget count badge in the README."""
    if not os.path.exists(README_PATH):
        return
    
    widget_count = get_widget_count()
    new_badge = f"![Widget Count](https://img.shields.io/badge/widget%20Count-{widget_count}-blue?style=social&link=https%3A%2F%2Fgithub.com%2FAdityaTummuri%2FAwesomeWidgets%2Ftree%2Fmain%2Fwidgets)"

    with open(README_PATH, "r+", encoding="utf-8") as f:
        lines = f.readlines()
        updated_lines = [new_badge + "\n" if line.startswith("![Widget Count]") else line for line in lines]

        if lines != updated_lines:
            f.seek(0)
            f.writelines(updated_lines)
            f.truncate()
            print(f"Updated widget count badge to {widget_count}")
        else:
            print("Widget count badge is already up to date.")

MARKER = "<!-- new-widgets: update_readme.py adds newly found widgets below this line -->"


def get_existing_widgets():
    """Names (lower case) of every widget the README already links to."""
    if not os.path.exists(README_PATH):
        return set()

    with open(README_PATH, "r", encoding="utf-8") as f:
        content = f.read()

    return {name.lower() for name in re.findall(r"widgets/([^)\s'\"]+?)\.kwgt", content)}


def get_widget_details():
    """Finds .kwgt files the README does not mention yet, with their preview image."""
    widgets = []
    existing_widgets = get_existing_widgets()
    previews = {p.lower(): p for p in os.listdir(PREVIEWS_DIR)}

    for file in sorted(os.listdir(WIDGETS_DIR)):
        if not file.endswith(".kwgt"):
            continue
        stem = file[:-len(".kwgt")]
        if stem.lower() in existing_widgets:
            continue  # already in README
        preview = previews.get(f"{stem}.kwgt.png".lower()) or previews.get(f"{stem}Dark.kwgt.png".lower())
        widgets.append((stem.replace("_", " "), file, preview))

    return widgets


def append_to_readme(widgets):
    """Adds new widgets to the gallery, just below the marker line."""
    if not widgets:
        print("No new widgets found.")
        return False

    lines = []
    for widget_name, file, preview in widgets:
        lines.append(f"\n- **[{widget_name}](widgets/{file})**")
        if preview:
            lines.append(f"  <br><img src='docs/previews/{preview}' alt='{widget_name}' height='150'>")

    with open(README_PATH, "r", encoding="utf-8") as f:
        content = f.read()
    block = "\n".join(lines)
    if MARKER in content:
        content = content.replace(MARKER, MARKER + "\n" + block, 1)
    else:
        content = content.rstrip("\n") + "\n" + block + "\n"
    with open(README_PATH, "w", encoding="utf-8") as f:
        f.write(content)

    return True


if __name__ == "__main__":
    update_widget_count()
    new_widgets = get_widget_details()
    if append_to_readme(new_widgets):
        print(f"README updated with {len(new_widgets)} new widgets.")
        sys.exit(0)
    else:
        print("No updates made.")
        sys.exit(1)
