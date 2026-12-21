package com.quizapp.util;

import java.util.ArrayList;
import java.util.List;

// Splits CSV text (as saved by Excel or Google Sheets) into rows of cells. Knows the CSV rules:
//   a,b,c                      three cells
//   "Hello, world",b           a comma inside quotes is part of the cell
//   "He said ""hi""",b         two quotes inside quotes = one quote character
//   "line one\nline two"       a line break inside quotes is part of the cell
// Line endings \n (Mac), \r\n (Windows) and \r all work; the invisible "BOM" Excel puts at the start is removed.
// It only splits: deciding whether a row makes sense is the Service's job.
public final class CsvParser {

    // One row and the line in the file where it starts (for error messages like "Line 4: ...").
    public record Row(int line, List<String> cells) {
        // True for an empty line or a row of empty cells (",,,,," from a spreadsheet): it is skipped.
        public boolean isBlank() {
            return cells.stream().allMatch(String::isBlank);
        }
    }

    private CsvParser() { }

    public static List<Row> parse(String text) {
        if (text.startsWith("\uFEFF")) {
            text = text.substring(1);
        }
        List<Row> rows = new ArrayList<>();
        List<String> cells = new ArrayList<>();
        StringBuilder cell = new StringBuilder();
        boolean inQuotes = false;
        int line = 1;
        int rowStart = 1;
        int i = 0;
        while (i < text.length()) {
            char ch = text.charAt(i);
            if (inQuotes) {
                if (ch == '"' && i + 1 < text.length() && text.charAt(i + 1) == '"') {
                    cell.append('"');            // "" -> "
                    i++;
                } else if (ch == '"') {
                    inQuotes = false;            // closing quote
                } else {
                    if (ch == '\n') {
                        line++;
                    }
                    cell.append(ch);
                }
            } else if (ch == '"') {
                inQuotes = true;
            } else if (ch == ',') {
                cells.add(cell.toString());
                cell.setLength(0);
            } else if (ch == '\r' || ch == '\n') {
                if (ch == '\r' && i + 1 < text.length() && text.charAt(i + 1) == '\n') {
                    i++;                         // \r\n counts as one line break
                }
                cells.add(cell.toString());
                cell.setLength(0);
                rows.add(new Row(rowStart, List.copyOf(cells)));
                cells.clear();
                line++;
                rowStart = line;
            } else {
                cell.append(ch);
            }
            i++;
        }
        if (inQuotes) {
            throw new IllegalArgumentException("Line " + rowStart + ": a quote \" is opened but never closed.");
        }
        if (cell.length() > 0 || !cells.isEmpty()) {   // last row without a line break at the end
            cells.add(cell.toString());
            rows.add(new Row(rowStart, List.copyOf(cells)));
        }
        return rows;
    }
}
