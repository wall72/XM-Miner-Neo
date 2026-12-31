package xmminer.xmserver;

import java.util.ListResourceBundle;

/** 서버 화면 문구의 영문 묶음입니다(SPEC-20261231-ui-language-server D-2). */
public class ServerText_En extends ListResourceBundle {

    @Override
    protected Object[][] getContents() {
        return new Object[][] {
            { "db.notConnected", "Not connected to the database." },
            { "db.notConfigured", "DB Extract is not configured. Open the node's Properties first." },
            { "db.badLoginText", "The URL, login ID and password must not contain '^' or a line break." },
            { "db.loginNotSaved", "Could not save the login information." },
            { "db.settingsNotSaved", "Could not write the settings file." },
            { "db.emptyLogin", "Enter the login ID and password." },
            { "db.unreadableLogin",
                "Could not read the saved password. Open the node's Properties and log in again." },
            { "db.connectFailed", "Could not connect to the Oracle database." },
            { "db.connectFailedCode", "Could not connect to the Oracle database (error code %d)." },
            { "db.onlyThin", "Only Oracle thin URLs (%s...) are supported." },
            { "db.settingsUnreadable", "Could not read the settings file." },
            { "db.tableListFailed", "Could not read the table list of the database." },
            { "db.columnListFailed", "Could not read the column list of the table." },
            { "db.relatedFailed", "Could not read the related tables." },
            { "db.tableDataFailed", "Could not read the table data." },
            { "db.sqlFailed", "Could not create the SQL." },
            { "db.previewFailed", "Could not read the preview." },
            { "db.errorSql", "DB error (code %d, SQLState %s)" },
            { "db.errorOther", "DB error (%s)" },
            { "db.extractNotConfigured", "DB Extract is not configured." },
            { "db.metadataNotWritten", "Could not write the metadata file." },
            { "db.columnTypeRequired", "Every column needs a column type." },
            { "db.columnTypeUnsupported", "Unsupported column type." },
            { "db.multipleForeignKeys", "There is more than one foreign key between two of the selected tables." },
            { "db.tablesNotConnected", "The selected tables are not all connected by foreign keys." },
            { "db.tableNameNotPlain", "Table name is not a plain Oracle identifier." },
            { "db.tableNameUnknown", "Table name is not in the table list of this connection." },
            { "db.columnNameNotPlain", "Column name is not a plain Oracle identifier." },
            { "db.columnNameUnknown", "Column name is not in the column list of its table." },
            { "db.listsRequired", "Column and table lists are required." },
            { "db.columnNotQualified", "Column name must be qualified with a table of this query." },
            { "db.selectColumn", "Select at least one column and its table." },
            { "db.extractFilesNotWritten", "Could not write the extracted data or index files." },
            { "db.extractRowMismatch",
                "The extracted file does not have the same number of rows as the query result." },
            { "db.extractNotWritten", "Could not write the extracted data (%s)." },
            { "db.extractRowDelimiter", "Extraction failed at row %d (a value contains ';' or a line break)." },
            { "db.extractRowCode", "Extraction failed at row %d (error code %d)." },
            { "db.extractRowError", "Extraction failed at row %d (%s)." },
            { "db.tempFile", "Could not create the temporary extraction file." },
            { "db.noValue", "(no value)" },
            { "progress.preparing", "Preparing ..." },
            { "progress.calculating", "Calculating ..." },
            { "progress.estimating", "Estimating ..." },
            { "progress.finished", "Finished!" },
            { "date.am", "AM" },
            { "date.pm", "PM" },
        };
    }
}
