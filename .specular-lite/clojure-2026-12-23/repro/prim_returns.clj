;; the same method body given to reify, proxy and a functional-interface conversion: what does Java get for each primitive return type?
(println (clojure-version))
(def values {:long 5 :int (int 5) :big 5N :double 5.7 :ratio 11/2 :dec 5.7M :nil nil :true true :char \a :too-big 5000000000 :nan ##NaN :neg -1 :string "x" :byte (byte 5) :float (float 5.5)})
(defn r [f] (try (let [x (f)] [(.getSimpleName (class x)) x]) (catch Throwable t (.getSimpleName (class t)))))
(def v nil) (defn body [& _] v)
(def makers
  {:int [#(.getAsInt ^java.util.function.IntSupplier (reify java.util.function.IntSupplier (getAsInt [_] (body)))) #(.getAsInt ^java.util.function.IntSupplier (proxy [java.util.function.IntSupplier] [] (getAsInt [] (body)))) #(let [^java.util.function.IntSupplier s (fn [] (body))] (.getAsInt s))]
   :long [#(.getAsLong ^java.util.function.LongSupplier (reify java.util.function.LongSupplier (getAsLong [_] (body)))) #(.getAsLong ^java.util.function.LongSupplier (proxy [java.util.function.LongSupplier] [] (getAsLong [] (body)))) #(let [^java.util.function.LongSupplier s (fn [] (body))] (.getAsLong s))]
   :double [#(.getAsDouble ^java.util.function.DoubleSupplier (reify java.util.function.DoubleSupplier (getAsDouble [_] (body)))) #(.getAsDouble ^java.util.function.DoubleSupplier (proxy [java.util.function.DoubleSupplier] [] (getAsDouble [] (body)))) #(let [^java.util.function.DoubleSupplier s (fn [] (body))] (.getAsDouble s))]
   :boolean [#(.getAsBoolean ^java.util.function.BooleanSupplier (reify java.util.function.BooleanSupplier (getAsBoolean [_] (body)))) #(.getAsBoolean ^java.util.function.BooleanSupplier (proxy [java.util.function.BooleanSupplier] [] (getAsBoolean [] (body)))) #(let [^java.util.function.BooleanSupplier s (fn [] (body))] (.getAsBoolean s))]
   :char [#(.charAt ^CharSequence (reify CharSequence (charAt [_ i] (body))) 0) #(.charAt ^CharSequence (proxy [CharSequence] [] (charAt [i] (body))) 0)]
   :short [#(.readShort ^java.io.DataInput (reify java.io.DataInput (readShort [_] (body)))) #(.readShort ^java.io.DataInput (proxy [java.io.DataInput] [] (readShort [] (body))))]
   :byte [#(.readByte ^java.io.DataInput (reify java.io.DataInput (readByte [_] (body)))) #(.readByte ^java.io.DataInput (proxy [java.io.DataInput] [] (readByte [] (body))))]
   :float [#(.readFloat ^java.io.DataInput (reify java.io.DataInput (readFloat [_] (body)))) #(.readFloat ^java.io.DataInput (proxy [java.io.DataInput] [] (readFloat [] (body))))]
   :comparator [#(.compare ^java.util.Comparator (reify java.util.Comparator (compare [_ a b] (body))) 1 2) #(.compare ^java.util.Comparator (proxy [java.util.Comparator] [] (compare [a b] (body))) 1 2) #(.compare ^java.util.Comparator (fn [a b] (body)) 1 2)]})
(doseq [[t fs] makers [k x] values] (alter-var-root #'v (constantly x)) (let [rs (map r fs)] (when-not (apply = (map str rs)) (println (format "%-11s body returns %-9s" t k) "reify" (first rs) "| proxy" (second rs) (if (nth rs 2 nil) (str "| fn " (nth rs 2)) "")))))
