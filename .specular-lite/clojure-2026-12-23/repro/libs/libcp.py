import zipfile,glob,os,re,sys
base=os.path.expanduser('~/.m2/repository/')
want='''aero/aero alandipert/interpol8 babashka/process borkdude/dynaload borkdude/edamame borkdude/graal.locking borkdude/sci.impl.reflector buddy/buddy-core buddy/buddy-sign camel-snake-kebab/camel-snake-kebab cheshire/cheshire clj-commons/clj-yaml clj-commons/pretty clj-time/clj-time clj-tuple/clj-tuple clout/clout com/aphyr/bifurcan-clj io/lacuna/bifurcan com/aphyr/tesser.core com/bhauman/spell-spec com/cognitect/anomalies com/cognitect/transit-clj com/cognitect/transit-java com/gfredericks/test.chuck com/github/seancorfield/honeysql com/github/seancorfield/next.jdbc com/hypirion/io com/rpl/specter com/taoensso/encore com/taoensso/nippy com/taoensso/truss com/taoensso/tufte com/wsscode/cljc-misc com/wsscode/pathom3 com/fulcrologic/guardrails crypto-equality/crypto-equality crypto-random/crypto-random dev/weavejester/cljfmt dom-top/dom-top edn-query-language/eql environ/environ expound/expound fipp/fipp funcool/promesa garden/garden hiccup/hiccup insn/insn instaparse/instaparse integrant/integrant io/aviso/pretty io/github/nextjournal/markdown io/replikativ/datalog-parser juji/editscript lambdaisland/clj-diff lambdaisland/deep-diff2 lambdaisland/regal manifold/manifold org/clj-commons/byte-streams org/clj-commons/claypoole org/clj-commons/dirigiste org/clj-commons/primitive-math marick/suchwow markdown-clj/markdown-clj meander/epsilon medley/medley meta-merge/meta-merge metametadata/multiset metosin/jsonista metosin/malli metosin/muuntaja metosin/reitit-core metosin/reitit-ring metosin/reitit-malli metosin/reitit-spec metosin/reitit-middleware metosin/schema-tools metosin/sieppari metosin/spec-tools mvxcvi/alphabase mvxcvi/arrangement mvxcvi/multiformats mvxcvi/puget net/cgrand/macrovich nubank/matcher-combinators orchestra/orchestra org/babashka/sci org/clojure/algo.generic org/clojure/core.async org/clojure/core.cache org/clojure/core.logic org/clojure/core.memoize org/clojure/core.rrb-vector org/clojure/core.specs.alpha org/clojure/core.unify org/clojure/data.codec org/clojure/data.csv org/clojure/data.fressian org/clojure/data.generators org/clojure/data.int-map org/clojure/data.json org/clojure/data.priority-map org/clojure/data.xml org/clojure/java.classpath org/clojure/java.data org/clojure/math.combinatorics org/clojure/spec.alpha org/clojure/test.check org/clojure/test.generative org/clojure/tools.analyzer org/clojure/tools.analyzer.jvm org/clojure/tools.cli org/clojure/tools.logging org/clojure/tools.macro org/clojure/tools.namespace org/clojure/tools.reader org/flatland/ordered parinferish/parinferish potemkin/potemkin prismatic/schema progrock/progrock rewrite-clj/rewrite-clj riddley/riddley ring/ring-codec ring/ring-core ring/ring-headers ring/ring-anti-forgery org/ring-clojure/ring-core-protocols org/ring-clojure/ring-websocket-protocols selmer/selmer slingshot/slingshot tech/droit/clj-diff tigris/tigris version-clj/version-clj weavejester/dependency zprint/zprint com/cnuernber/ham-fisted io/jepsen/history jepsen/txn/jepsen.txn io/jepsen/generator knossos/knossos com/bhauman/spell-spec'''.split()
jpref=['com/fasterxml/jackson','joda-time','org/ow2/asm','commons-codec','commons-io','commons-fileupload','org/fressian','org/msgpack','org/yaml','org/roaringbitmap','it/unimi/dsi','com/dean','org/tukaani','at/yawk','org/lz4','com/googlecode/juniversalchardet','javax/xml','org/bouncycastle','org/jctools','potemkin','org/slf4j/slf4j-api','org/apache/commons','com/googlecode/json-simple','javax/servlet','org/reactivestreams','net/openhft','com/github/ben-manes/caffeine','com/google/guava','org/snakeyaml','camel']
def newest(vs): return sorted(vs)[-1]
arts={}
for j in glob.glob(base+'**/*.jar',recursive=True):
    if re.search(r'-(sources|javadoc|tests|test)\.jar$',j): continue
    rel=j[len(base):].split('/')
    if len(rel)<4: continue
    a='/'.join(rel[:-2]); v=rel[-2]
    key=[int(x) if x.isdigit() else -1 for x in re.split(r'[.\-]',v)]
    arts.setdefault(a,[]).append((key,j))
cp=[];lib=[]
for a in sorted(arts):
    j=newest(arts[a])[1]
    if a in want: lib.append(j);cp.append(j)
    elif any(a.startswith(p) for p in jpref): cp.append(j)
if sys.argv[1]=='cp': print(':'.join(cp))
else:
    for j in lib:
        for i in zipfile.ZipFile(j).namelist():
            if re.search(r'\.cljc?$',i) and not re.search(r'(^|/)(data_readers|deps|user|project)\.cljc?$|META-INF|cljs/|_test\.|/test/|clj-kondo|/clj_kondo',i):
                print(j[len(base):].split('/')[-3]+' '+re.sub(r'\.cljc?$','',i).replace('/','.').replace('_','-'))
