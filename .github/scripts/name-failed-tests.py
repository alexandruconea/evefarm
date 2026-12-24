"""Writes the tests that failed as notes on the page of the run, which anyone can read without the log."""
import pathlib
import sys
import xml.etree.ElementTree as ElementTree

LONGEST_NOTE = 1500


def escaped(text):
    return text.replace("%", "%25").replace("\r", "%0D").replace("\n", "%0A")


def main(folder):
    failed = 0
    for report in sorted(pathlib.Path(folder).glob("TEST-*.xml")):
        for test in ElementTree.parse(report).getroot().iter("testcase"):
            for problem in test.findall("failure") + test.findall("error"):
                failed += 1
                name = f"{test.get('classname').rsplit('.', 1)[-1]}.{test.get('name')}"
                details = (problem.text or problem.get("message") or "").strip()[:LONGEST_NOTE]
                print(f"::error::{escaped(name + chr(10) + details)}")
    if not failed:
        print("::error::No test failed; the build stopped for another reason")


if __name__ == "__main__":
    sys.stdout.reconfigure(encoding="utf-8")
    main(sys.argv[1])
