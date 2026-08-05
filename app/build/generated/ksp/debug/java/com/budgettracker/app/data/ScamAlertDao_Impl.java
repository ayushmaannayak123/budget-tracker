package com.budgettracker.app.data;

import android.database.Cursor;
import androidx.annotation.NonNull;
import androidx.room.CoroutinesRoom;
import androidx.room.EntityDeletionOrUpdateAdapter;
import androidx.room.EntityInsertionAdapter;
import androidx.room.RoomDatabase;
import androidx.room.RoomSQLiteQuery;
import androidx.room.SharedSQLiteStatement;
import androidx.room.util.CursorUtil;
import androidx.room.util.DBUtil;
import androidx.sqlite.db.SupportSQLiteStatement;
import java.lang.Class;
import java.lang.Exception;
import java.lang.Integer;
import java.lang.Long;
import java.lang.Object;
import java.lang.Override;
import java.lang.String;
import java.lang.SuppressWarnings;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.Callable;
import javax.annotation.processing.Generated;
import kotlin.Unit;
import kotlin.coroutines.Continuation;
import kotlinx.coroutines.flow.Flow;

@Generated("androidx.room.RoomProcessor")
@SuppressWarnings({"unchecked", "deprecation"})
public final class ScamAlertDao_Impl implements ScamAlertDao {
  private final RoomDatabase __db;

  private final EntityInsertionAdapter<ScamAlert> __insertionAdapterOfScamAlert;

  private final EntityDeletionOrUpdateAdapter<ScamAlert> __updateAdapterOfScamAlert;

  private final SharedSQLiteStatement __preparedStmtOfDelete;

  public ScamAlertDao_Impl(@NonNull final RoomDatabase __db) {
    this.__db = __db;
    this.__insertionAdapterOfScamAlert = new EntityInsertionAdapter<ScamAlert>(__db) {
      @Override
      @NonNull
      protected String createQuery() {
        return "INSERT OR ABORT INTO `scam_alerts` (`id`,`messageText`,`riskScore`,`riskLevel`,`matchedSignals`,`sourceApp`,`timestamp`,`origin`,`reviewed`,`userFeedback`) VALUES (nullif(?, 0),?,?,?,?,?,?,?,?,?)";
      }

      @Override
      protected void bind(@NonNull final SupportSQLiteStatement statement,
          @NonNull final ScamAlert entity) {
        statement.bindLong(1, entity.getId());
        statement.bindString(2, entity.getMessageText());
        statement.bindDouble(3, entity.getRiskScore());
        statement.bindString(4, entity.getRiskLevel());
        statement.bindString(5, entity.getMatchedSignals());
        statement.bindString(6, entity.getSourceApp());
        statement.bindLong(7, entity.getTimestamp());
        statement.bindString(8, entity.getOrigin());
        final int _tmp = entity.getReviewed() ? 1 : 0;
        statement.bindLong(9, _tmp);
        if (entity.getUserFeedback() == null) {
          statement.bindNull(10);
        } else {
          statement.bindString(10, entity.getUserFeedback());
        }
      }
    };
    this.__updateAdapterOfScamAlert = new EntityDeletionOrUpdateAdapter<ScamAlert>(__db) {
      @Override
      @NonNull
      protected String createQuery() {
        return "UPDATE OR ABORT `scam_alerts` SET `id` = ?,`messageText` = ?,`riskScore` = ?,`riskLevel` = ?,`matchedSignals` = ?,`sourceApp` = ?,`timestamp` = ?,`origin` = ?,`reviewed` = ?,`userFeedback` = ? WHERE `id` = ?";
      }

      @Override
      protected void bind(@NonNull final SupportSQLiteStatement statement,
          @NonNull final ScamAlert entity) {
        statement.bindLong(1, entity.getId());
        statement.bindString(2, entity.getMessageText());
        statement.bindDouble(3, entity.getRiskScore());
        statement.bindString(4, entity.getRiskLevel());
        statement.bindString(5, entity.getMatchedSignals());
        statement.bindString(6, entity.getSourceApp());
        statement.bindLong(7, entity.getTimestamp());
        statement.bindString(8, entity.getOrigin());
        final int _tmp = entity.getReviewed() ? 1 : 0;
        statement.bindLong(9, _tmp);
        if (entity.getUserFeedback() == null) {
          statement.bindNull(10);
        } else {
          statement.bindString(10, entity.getUserFeedback());
        }
        statement.bindLong(11, entity.getId());
      }
    };
    this.__preparedStmtOfDelete = new SharedSQLiteStatement(__db) {
      @Override
      @NonNull
      public String createQuery() {
        final String _query = "DELETE FROM scam_alerts WHERE id = ?";
        return _query;
      }
    };
  }

  @Override
  public Object insert(final ScamAlert alert, final Continuation<? super Long> $completion) {
    return CoroutinesRoom.execute(__db, true, new Callable<Long>() {
      @Override
      @NonNull
      public Long call() throws Exception {
        __db.beginTransaction();
        try {
          final Long _result = __insertionAdapterOfScamAlert.insertAndReturnId(alert);
          __db.setTransactionSuccessful();
          return _result;
        } finally {
          __db.endTransaction();
        }
      }
    }, $completion);
  }

  @Override
  public Object update(final ScamAlert alert, final Continuation<? super Unit> $completion) {
    return CoroutinesRoom.execute(__db, true, new Callable<Unit>() {
      @Override
      @NonNull
      public Unit call() throws Exception {
        __db.beginTransaction();
        try {
          __updateAdapterOfScamAlert.handle(alert);
          __db.setTransactionSuccessful();
          return Unit.INSTANCE;
        } finally {
          __db.endTransaction();
        }
      }
    }, $completion);
  }

  @Override
  public Object delete(final long id, final Continuation<? super Unit> $completion) {
    return CoroutinesRoom.execute(__db, true, new Callable<Unit>() {
      @Override
      @NonNull
      public Unit call() throws Exception {
        final SupportSQLiteStatement _stmt = __preparedStmtOfDelete.acquire();
        int _argIndex = 1;
        _stmt.bindLong(_argIndex, id);
        try {
          __db.beginTransaction();
          try {
            _stmt.executeUpdateDelete();
            __db.setTransactionSuccessful();
            return Unit.INSTANCE;
          } finally {
            __db.endTransaction();
          }
        } finally {
          __preparedStmtOfDelete.release(_stmt);
        }
      }
    }, $completion);
  }

  @Override
  public Flow<List<ScamAlert>> getAll() {
    final String _sql = "SELECT * FROM scam_alerts ORDER BY timestamp DESC";
    final RoomSQLiteQuery _statement = RoomSQLiteQuery.acquire(_sql, 0);
    return CoroutinesRoom.createFlow(__db, false, new String[] {"scam_alerts"}, new Callable<List<ScamAlert>>() {
      @Override
      @NonNull
      public List<ScamAlert> call() throws Exception {
        final Cursor _cursor = DBUtil.query(__db, _statement, false, null);
        try {
          final int _cursorIndexOfId = CursorUtil.getColumnIndexOrThrow(_cursor, "id");
          final int _cursorIndexOfMessageText = CursorUtil.getColumnIndexOrThrow(_cursor, "messageText");
          final int _cursorIndexOfRiskScore = CursorUtil.getColumnIndexOrThrow(_cursor, "riskScore");
          final int _cursorIndexOfRiskLevel = CursorUtil.getColumnIndexOrThrow(_cursor, "riskLevel");
          final int _cursorIndexOfMatchedSignals = CursorUtil.getColumnIndexOrThrow(_cursor, "matchedSignals");
          final int _cursorIndexOfSourceApp = CursorUtil.getColumnIndexOrThrow(_cursor, "sourceApp");
          final int _cursorIndexOfTimestamp = CursorUtil.getColumnIndexOrThrow(_cursor, "timestamp");
          final int _cursorIndexOfOrigin = CursorUtil.getColumnIndexOrThrow(_cursor, "origin");
          final int _cursorIndexOfReviewed = CursorUtil.getColumnIndexOrThrow(_cursor, "reviewed");
          final int _cursorIndexOfUserFeedback = CursorUtil.getColumnIndexOrThrow(_cursor, "userFeedback");
          final List<ScamAlert> _result = new ArrayList<ScamAlert>(_cursor.getCount());
          while (_cursor.moveToNext()) {
            final ScamAlert _item;
            final long _tmpId;
            _tmpId = _cursor.getLong(_cursorIndexOfId);
            final String _tmpMessageText;
            _tmpMessageText = _cursor.getString(_cursorIndexOfMessageText);
            final float _tmpRiskScore;
            _tmpRiskScore = _cursor.getFloat(_cursorIndexOfRiskScore);
            final String _tmpRiskLevel;
            _tmpRiskLevel = _cursor.getString(_cursorIndexOfRiskLevel);
            final String _tmpMatchedSignals;
            _tmpMatchedSignals = _cursor.getString(_cursorIndexOfMatchedSignals);
            final String _tmpSourceApp;
            _tmpSourceApp = _cursor.getString(_cursorIndexOfSourceApp);
            final long _tmpTimestamp;
            _tmpTimestamp = _cursor.getLong(_cursorIndexOfTimestamp);
            final String _tmpOrigin;
            _tmpOrigin = _cursor.getString(_cursorIndexOfOrigin);
            final boolean _tmpReviewed;
            final int _tmp;
            _tmp = _cursor.getInt(_cursorIndexOfReviewed);
            _tmpReviewed = _tmp != 0;
            final String _tmpUserFeedback;
            if (_cursor.isNull(_cursorIndexOfUserFeedback)) {
              _tmpUserFeedback = null;
            } else {
              _tmpUserFeedback = _cursor.getString(_cursorIndexOfUserFeedback);
            }
            _item = new ScamAlert(_tmpId,_tmpMessageText,_tmpRiskScore,_tmpRiskLevel,_tmpMatchedSignals,_tmpSourceApp,_tmpTimestamp,_tmpOrigin,_tmpReviewed,_tmpUserFeedback);
            _result.add(_item);
          }
          return _result;
        } finally {
          _cursor.close();
        }
      }

      @Override
      protected void finalize() {
        _statement.release();
      }
    });
  }

  @Override
  public Flow<Integer> getUnreviewedCount() {
    final String _sql = "SELECT COUNT(*) FROM scam_alerts WHERE reviewed = 0";
    final RoomSQLiteQuery _statement = RoomSQLiteQuery.acquire(_sql, 0);
    return CoroutinesRoom.createFlow(__db, false, new String[] {"scam_alerts"}, new Callable<Integer>() {
      @Override
      @NonNull
      public Integer call() throws Exception {
        final Cursor _cursor = DBUtil.query(__db, _statement, false, null);
        try {
          final Integer _result;
          if (_cursor.moveToFirst()) {
            final int _tmp;
            _tmp = _cursor.getInt(0);
            _result = _tmp;
          } else {
            _result = 0;
          }
          return _result;
        } finally {
          _cursor.close();
        }
      }

      @Override
      protected void finalize() {
        _statement.release();
      }
    });
  }

  @NonNull
  public static List<Class<?>> getRequiredConverters() {
    return Collections.emptyList();
  }
}
