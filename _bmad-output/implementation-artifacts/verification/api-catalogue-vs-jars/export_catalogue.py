import sqlite3
c=sqlite3.connect('file:D:/tmp/hybrid-eval/livecopy/index/2024.0/b-a8f8520e8e41bf76bb610d5e1d23b23bfa7a4fa77ec2702ae9d63242fed3dd24/catalog.sqlite?mode=ro&immutable=1',uri=True)
open('cat.tsv','w',encoding='utf-8',newline='\n').writelines('\t'.join(r)+'\n' for r in c.execute("select kind,type_fqn,simple_name,anchor from records"))
