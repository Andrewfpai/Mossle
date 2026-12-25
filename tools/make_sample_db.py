"""
Builds a sample database for trying the app: Sep-Dec 2026 entries, a ¥1,500 monthly budget,
four accounts, three saved Consultant chats (one with a plan) in two sections,\nmade-up Claude usage, and one remembered note.

    python tools/make_sample_db.py composeApp/schemas/com.personal.finance.data.AppDatabase/3.json sample.db

Then load it into the emulator (this wipes the app's data there, including any saved API key):

    adb shell pm clear com.personal.finance
    adb push sample.db /data/local/tmp/sample.db
    adb shell run-as com.personal.finance mkdir -p databases
    adb shell run-as com.personal.finance cp /data/local/tmp/sample.db databases/finance.db

Every figure is made up. The sample chat reply was written by hand, not by Claude.
"""
import json, sqlite3, sys, os, time
schema = json.load(open(sys.argv[1], encoding='utf-8'))['database']
out = sys.argv[2]
if os.path.exists(out): os.remove(out)
db = sqlite3.connect(out)
for e in schema['entities']:
    db.execute(e['createSql'].replace('${TABLE_NAME}', e['tableName']))
    for ix in e.get('indices', []):
        db.execute(ix['createSql'].replace('${TABLE_NAME}', e['tableName']))
for q in schema['setupQueries']:
    db.execute(q)
db.execute("INSERT OR REPLACE INTO room_master_table (id,identity_hash) VALUES(42, ?)", (schema['identityHash'],))
db.execute("INSERT INTO account (id,name,kind,openingBalanceFen,sortOrder,archived) VALUES (1,'WeChat Pay','WECHAT',120000,0,0),(2,'Alipay','ALIPAY',250000,1,0),(3,'Cash','CASH',0,2,0),(4,'Bank card','BANK',500000,3,0)")
cats=[(1,'Food','food','EXPENSE'),(2,'Jajan','jajan','EXPENSE'),(3,'Transport','transport','EXPENSE'),(4,'Shopping','shopping','EXPENSE'),(5,'Subscriptions','subscriptions','EXPENSE'),(6,'Allowance','allowance','INCOME')]
for i,(cid,n,ic,k) in enumerate(cats):
    db.execute("INSERT INTO category (id,name,iconKey,kind,sortOrder,archived) VALUES (?,?,?,?,?,0)",(cid,n,ic,k,i))
def ms(y,m,d,h,mi):  # Asia/Shanghai = UTC+8
    import calendar
    return (calendar.timegm((y,m,d,h,mi,0)) - 8*3600)*1000
rows=[
 ('EXPENSE',2500,1,1,None,'Canteen lunch',ms(2026,12,1,12,10)),
 ('EXPENSE',1800,2,1,None,'Milk tea, Chagee',ms(2026,12,3,16,0)),
 ('EXPENSE',1800,2,1,None,'Milk tea',ms(2026,12,8,15,30)),
 ('EXPENSE',2200,2,2,None,'Milk tea + snack',ms(2026,12,12,17,0)),
 ('EXPENSE',3600,3,1,None,'Didi home, metro closed',ms(2026,12,13,1,10)),
 ('EXPENSE',1500,3,1,None,'Didi to mall',ms(2026,12,20,13,0)),
 ('EXPENSE',2100,3,1,None,'Didi',ms(2026,12,23,12,40)),
 ('EXPENSE',1500,5,4,None,'Music app',ms(2026,12,5,9,0)),
 ('EXPENSE',29900,4,2,None,'Taobao jacket',ms(2026,12,15,21,0)),
 ('EXPENSE',3200,1,1,None,'Hotpot with friends',ms(2026,12,19,19,0)),
 ('INCOME',200000,6,4,None,'Monthly allowance',ms(2026,12,1,9,0)),
 ('TRANSFER',50000,None,4,1,'Top up WeChat',ms(2026,12,2,10,0)),
]
for d in range(1, 25):
    rows.append(('EXPENSE', [2200,2500,1800,2800,3000][d % 5], 1, 1, None, ['Canteen lunch','Noodles','Jianbing','Canteen','Malatang'][d % 5], ms(2026,12,d,12,20)))
for d in (2, 6, 10, 16, 18, 21):
    rows.append(('EXPENSE', 1800, 2, 1, None, 'Milk tea', ms(2026,12,d,16,10)))
rows.append(('EXPENSE', 18000, 4, 2, None, 'Concert ticket', ms(2026,12,11,20,0)))
# Christmas morning, so the Today card has something to show.
rows.append(('EXPENSE', 800, 1, 1, None, 'Baozi breakfast', ms(2026,12,25,8,30)))
rows.append(('EXPENSE', 1600, 2, 1, None, 'Milk tea', ms(2026,12,25,10,15)))
# Sep-Nov: a steady pattern, with November running higher (more milk tea and Didi).
import random
rnd = random.Random(7)
for (y, mo, days, tea_n, didi_n) in [(2026, 9, 30, 5, 2), (2026, 10, 31, 6, 3), (2026, 11, 30, 10, 6)]:
    rows.append(('INCOME', 200000, 6, 4, None, 'Monthly allowance', ms(y, mo, 1, 9, 0)))
    rows.append(('TRANSFER', 50000, None, 4, 1, 'Top up WeChat', ms(y, mo, 2, 10, 0)))
    rows.append(('EXPENSE', 1500, 5, 4, None, 'Music app', ms(y, mo, 5, 9, 0)))
    for d in range(1, days + 1):
        if rnd.random() < 0.8:
            rows.append(('EXPENSE', rnd.choice([1500, 1800, 2200, 2500, 2800]), 1, rnd.choice([1, 1, 2]), None, rnd.choice(['Canteen lunch', 'Canteen', 'Noodles', 'Jianbing']), ms(y, mo, d, 12, rnd.randint(0, 50))))
    for d in sorted(rnd.sample(range(1, days + 1), tea_n)):
        rows.append(('EXPENSE', rnd.choice([1600, 1800, 2000]), 2, 1, None, rnd.choice(['Milk tea', 'Milk tea, Chagee', 'Coffee']), ms(y, mo, d, 16, rnd.randint(0, 50))))
    for d in sorted(rnd.sample(range(1, days + 1), didi_n)):
        late = rnd.random() < 0.4
        rows.append(('EXPENSE', rnd.choice([1400, 1900, 2600, 3400]), 3, 1, None, 'Didi home, metro closed' if late else 'Didi', ms(y, mo, d, 0 if late else 13, rnd.randint(5, 55))))
    rows.append(('EXPENSE', rnd.choice([8900, 12900, 15900]), 4, 2, None, rnd.choice(['Taobao', 'Uniqlo', 'JD order']), ms(y, mo, 18, 21, 0)))
    if mo == 11:
        rows.append(('EXPENSE', 45900, 4, 2, None, 'Double 11 shoes', ms(y, mo, 11, 0, 30)))
for t,f,c,a,to,n,at in rows:
    db.execute("INSERT INTO entry (type,amountFen,categoryId,accountId,toAccountId,note,occurredAt,createdAt,updatedAt) VALUES (?,?,?,?,?,?,?,?,?)",(t,f,c,a,to,n,at,at,at))
db.execute("INSERT INTO setting (key,value) VALUES ('budget_fen','150000'),('month_start_day','1'),('last_account_id','1')")
names = [e['tableName'] for e in schema['entities']]
if 'chat_message' in names:
    import json as _j
    spent = db.execute("select sum(amountFen) from entry where type='EXPENSE' and occurredAt >= ? and occurredAt < ?", (ms(2026,12,1,0,0), ms(2026,12,25,0,0))).fetchone()[0]
    teas = db.execute("select count(*) from entry where categoryId=2 and occurredAt >= ? and occurredAt < ?", (ms(2026,12,1,0,0), ms(2026,12,25,0,0))).fetchone()[0]
    expected = 150000 * 24 // 31
    over = spent - expected
    yuan = lambda f: "¥{:,}".format(f // 100) + ("" if f % 100 == 0 else ".{:02d}".format(f % 100))
    reply = {"message": f"You've spent {yuan(spent)} so far, {yuan(over)} over an even pace with 8 days left. Here's a plan, least important first.",
             "plan": {"by": "by 31 Dec", "items": [
                {"category": "Jajan", "detail": f"{teas} milk teas this month. Keep it to 1 a week for the rest of December.", "saves_yuan": 40, "answers": []},
                {"category": "Shopping", "detail": "The ¥299 jacket and ¥180 concert are done; skip Taobao until the 31st.", "saves_yuan": 60, "answers": []},
                {"category": "Transport", "detail": "Two daytime Didi rides (20 and 23 Dec) while the metro ran. Was the one on 23 Dec needed?", "saves_yuan": 35, "answers": ["Yes, I was late", "No"]},
                {"category": "Subscriptions", "detail": "The music app renews in January. Cancel it if you don't use it.", "saves_yuan": 15, "answers": []}]},
             "remember": []}
    text = _j.dumps(reply, ensure_ascii=False)
    conv = ms(2026,12,24,10,0)
    t = ms(2026,12,24,10,5)
    db.execute("INSERT INTO chat_message (conversationId,role,text,contentJson,planAccepted,createdAt) VALUES (?,?,?,?,?,?)", (conv,'USER',"I'm over budget. What's your plan?",None,0,t))
    db.execute("INSERT INTO chat_message (conversationId,role,text,contentJson,planAccepted,createdAt) VALUES (?,?,?,?,?,?)", (conv,'CONTEXT',"MONEY SUMMARY (sample chat, written by hand)",None,0,t))
    db.execute("INSERT INTO chat_message (conversationId,role,text,contentJson,planAccepted,createdAt) VALUES (?,?,?,?,?,?)", (conv,'ASSISTANT',text,_j.dumps([{"type":"text","text":text}], ensure_ascii=False),0,t+20000))
    db.execute("INSERT INTO setting (key,value) VALUES ('consultant_conversation', ?)", (str(conv),))
    db.execute("INSERT INTO consultant_note (text,createdAt) VALUES (?,?)", ("The Didi at 1am on 13 Dec was needed: the metro had stopped.", t))
    print('dec spent', spent, 'expected', expected, 'over', over, 'teas', teas)
if 'conversation' in names:
    # Version 3: the chat list, sections and API usage. Two older one-question chats, the plan chat
    # filed under a section, and made-up token counts (no real API call was made).
    def chat(conv, at, question, message, section=None, usage=()):
        reply = _j.dumps({"message": message, "plan": None, "remember": []}, ensure_ascii=False)
        db.execute("INSERT INTO chat_message (conversationId,role,text,contentJson,planAccepted,createdAt) VALUES (?,?,?,?,?,?)", (conv,'USER',question,None,0,at))
        db.execute("INSERT INTO chat_message (conversationId,role,text,contentJson,planAccepted,createdAt) VALUES (?,?,?,?,?,?)", (conv,'CONTEXT',"MONEY SUMMARY (sample chat, written by hand)",None,0,at))
        db.execute("INSERT INTO chat_message (conversationId,role,text,contentJson,planAccepted,createdAt) VALUES (?,?,?,?,?,?)", (conv,'ASSISTANT',reply,_j.dumps([{"type":"text","text":reply}], ensure_ascii=False),0,at+15000))
        db.execute("INSERT INTO conversation (id,title,sectionId,createdAt,updatedAt) VALUES (?,?,?,?,?)", (conv, question[:40], section, at, at))
    db.execute("INSERT INTO chat_section (id,name,sortOrder) VALUES (1,'Budget plans',0),(2,'Purchases',1)")
    db.execute("INSERT INTO conversation (id,title,sectionId,createdAt,updatedAt) VALUES (?,?,?,?,?)", (conv, "I'm over budget. What's your plan?", 1, t, t+20000))
    c1 = ms(2026,11,28,21,0)
    chat(c1, c1, "Why is November different from October?",
         "November cost more mainly because of the ¥459 Double 11 shoes and more milk tea and Didi rides than October.")
    c2 = ms(2026,12,14,18,0)
    chat(c2, c2, "Can I afford something for ¥500?",
         "Not this month without going over: you have about ¥600 left for 17 days. In January it fits if you set it aside on the 1st.", section=2)
    # input, output, cache read, cache write per answer
    for cv, at, toks in [(c1, c1+15000, (9800, 620, 0, 2100)), (c2, c2+15000, (10400, 540, 0, 2200)),
                         (conv, t+20000, (2300, 1350, 9600, 1800))]:
        db.execute("INSERT INTO api_usage (conversationId,model,inputTokens,outputTokens,cacheReadTokens,cacheWriteTokens,createdAt) VALUES (?,?,?,?,?,?,?)", (cv, 'claude-opus-5-6') + toks + (at,))
db.execute("PRAGMA user_version = %d" % schema['version'])
db.commit(); db.execute("PRAGMA journal_mode=DELETE"); db.close()
print("ok", schema['version'], schema['identityHash'])
