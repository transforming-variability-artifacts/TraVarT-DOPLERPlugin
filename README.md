
# DOPLERPlugin
The DOPLERPlugin is a plugin for the [TraVarT](https://github.com/SECPS/TraVarT) ecosystem.
It enables the conversion of UVL feature models to Dopler decision models.

## Getting Started
The project is built with Maven and uses JDK 25.\
If you want to use or work on the project, simply clone it with git and import it as a Maven project in the IDE of your choice.

The plugin needs two other projects. They are not on Maven Central yet, so build them first:
1. [TraVarT](https://github.com/transforming-variability-artifacts/TraVarT): run `mvn install -DskipTests`
2. [TraVarT-DOPLER-Analysis](https://github.com/transforming-variability-artifacts/TraVarT-DOPLER-Analysis), the library with the DOPLER model, the parser and the writer: run `./mvnw install -DskipTests -Dspotless.check.skip=true -DskipHostNatives=true`. The last two options leave out the check of the code format and the download of the solvers, which the plugin does not need.

To check the installation, run `mvn verify` in the project root.

The entry point into the code is the class `DoplerPlugin`. From there, you get access to the `IModelTransformer`, `ISerializer`, `IDeserializer` and `IPrettyPrinter`.
- The `IModelTransformer` is responsible for transforming an UVL feature model to a Dopler decision model
- The `ISerializer` is responsible for converting a Dopler decision model to a string
- The `IDeserializer` is responsible for deserializing a string and creating a Dopler decision model with it
- The `IPrettyPrinter` is responsible for transforming a Dopler decision model into different representations  (like a table)


## Transformations
The `Transformer` functionality is divided into two parts:
1. A Dopler to UVL part that converts a Dopler decision model to an UVL feature model
2. An UVL to Dopler part that converts an UVL feature model to a Dopler decision model

There are also two different strategies for the transformation:
1. ONEWAY - With this strategy, all information is translated from one model to another that makes sense in the target model (e.g., mandatory features in UVL are not translated because there is no decision to make)
2. ROUNDTRIP - With this strategy, as much information as possible is kept (the target model will contain redundant and superfluous elements)  

In the following sections, the two transformation parts are described, including an outline of the transformation.\
The transformations are rule-based.

**The DOPLER library is the reference.** A decision model means exactly what [TraVarT-DOPLER-Analysis](https://github.com/transforming-variability-artifacts/TraVarT-DOPLER-Analysis) says (see `docs/SMTEncoding.md` there):
- A decision is taken if it is visible, or if a rule sets it.
- A rule only has an effect if its decision is taken.
- A decision that is not taken has no value.

This is different from a feature model, where a feature is only selected together with the features above it, and a constraint always has an effect. Both directions respect this, so the configurations stay the same.

### Not working
There are quite a few constructs that cannot be transformed from UVL to Dopler and from Dopler to UVL.\
This is a non-complete list of these constructs.

From UVL to Dopler
- Constraints with calculations (+, -, *, /), because DOPLER has none. The constraint is lost, and a warning is logged
- Type Numeric-Constraints (e.g., sum or avg)
- Numeric operations  (e.g., floor and ceil)
- The length of a string. Only `len(a) == 0` is possible
- The DOPLER library cannot read a model that sets and compares strings. This happens when strings are compared, and a feature has a string attribute (roundtrip), or all decisions are strings

- Values (features in an or or alternative group) with a word that starts with a minus or with digits and a minus, e.g., `1-a`, and the values `if`, `allow`, `disAllow`, `isTaken` and `getValue`. The DOPLER library cannot read them in a range
- Very large constraints with many nested `<=>`, `&` and `|` need a lot of memory (see rule 1.3.5). We did not find one in a real model
- Values with a single quote, e.g., `driver's seat`, in a condition or rule, because they cannot be written in quotes

From Dopler to UVL
- Visibilities and rules where `isTaken` depends on itself, e.g., `A` is visible if `isTaken(B)`, and `B` if `isTaken(A)`. The transformation stops with an error
- A decision that is not visible, and that is only taken because its own rule sets it to `false`. In the library, its other rules can then have an effect

---

### Transformation from UVL feature model to Dopler decision model
The transformation from UVL to Dopler is a three-step process:
1. Decisions are created from the feature tree
2. Rules are created from the conditions and then distributed to the decisions
3. More decisions and rules are created from attributes (only roundtrip)

The rules for the transformations are the following:

> ### Rule 1.1.1: Optional Group
> Let $G$ be an optional group.\
> Let $a_1$, $a_2$, ..., $a_n$ be boolean features and children of $G$.\
> Let $b_1$, $b_2$, ..., $b_m$ be non boolean features (e.g., string features) and children of $G$.\
> Then for every $a_i$ one boolean decision and for every $b_i$ one boolean and one type decision is created:
>|ID|Question|Type|Range|Cardinality|Constraint/Rule|Visible/relevant if  
>|  --------  |  -------  |  -------  |  -------  |  -------  |  -------  |  -------  |
>|$a_1$|$a_1$?|Boolean|false \| true||$rules(a_1)$|$visibility(a_1)$
>|$a_2$|$a_2$?|Boolean|false \| true||$rules(a_2)$|$visibility(a_2)$
>|...|...|...|...|||...
>|$a_n$|$a_n$?|Boolean|false \| true||$rules(a_n)$|$visibility(a_n)$
>|$b_1$|What $b_1$?|$type(b_1)$|||$rules(b_1)$|$b_1Check$  
>|$b_1Check$|$b_1$?|Boolean|false \| true|||$visibility(b_1)$
>|$b_2$|What $b_2$?|$type(b_2)$|||$rules(b_2)$|$b_2Check$ 
>|$b_2Check$|$b_2$?|Boolean|false \| true|||$visibility(b_2)$
>|...|...|...|...|||...
>|$b_m$|What $b_m$?|$type(b_m)$|||$rules(b_m)$|$b_mCheck$
>|$b_mCheck$|$b_m$?|Boolean|false \| true|||$visibility(b_m)$

> ### Rule 1.1.2: Alternative Group
> Let $G$ be an alternative group.\
> Let $a$ be the parent feature of $G$.\
> Let $a_1$, $a_2$, ..., $a_n$ be boolean features and children of $G$.\
> Let $b_1$, $b_2$, ..., $b_m$ be non boolean features (e.g., string features) and children of $G$.\
> Then one enumeration decision and $m$ type decisions are created:
>|ID|Question|Type|Range|Cardinality|Constraint/Rule|Visible/relevant if  
>|  --------  |  -------  |  -------  |  -------  |  -------  |  -------  |  -------  |
>|$a$|Which $a$?|Enumeration|$a_1$ \| $a_2$ \|  ... \| $a_n$ \| $b_1$ \| $b_2$ \|  ... \| $b_m$|1 : 1|$rules(a)$,<br> $rules(a_i)$,<br> $rules(b_j)$|$visibility(a)$
>|$b_1*$|What $b_1$?|$type(b_1)$||||$a.b_1$  
>|$b_2*$|What $b_2$?|$type(b_2)$||||$a.b_2$
>|...|...|...|...|||...
>|$b_m*$|What $b_m$?|$type(b_m)$||||$a.b_m$

> ### Rule 1.1.3: Or Group
> Let $G$ be an alternative group.\
> Let $a$ be the parent feature of $G$.\
> Let $a_1$, $a_2$, ..., $a_n$ be boolean features and children of $G$.\
> Let $b_1$, $b_2$, ..., $b_m$ be non boolean features (e.g., string features) and children of $G$.\
> Then one enumeration decision and $m$ type decisions are created:
>|ID|Question|Type|Range|Cardinality|Constraint/Rule|Visible/relevant if  
>|  --------  |  -------  |  -------  |  -------  |  -------  |  -------  |  -------  |
>|$a$|Which $a$?|Enumeration|$a_1$ \| $a_2$ \|  ... \| $a_n$ \| $b_1$ \| $b_2$ \|  ... \| $b_m$|1 : $n+m$|$rules(a)$,<br> $rules(a_i)$,<br> $rules(b_i)$|$visibility(a)$
>|$b_1*$|What $b_1$?|$type(b_1)$||||$a.b_1$  
>|$b_2*$|What $b_2$?|$type(b_2)$||||$a.b_2$
>|...|...|...||||...
>|$b_m*$|What $b_m$?|$type(b_m)$||||$a.b_m$

> ### Rule 1.1.4: Mandatory Group (one way)
> Let $G$ be a mandatory group.\
> Let $b_1$, $b_2$, ..., $b_m$ be non-boolean features (e.g., string features) and children of $G$.\
> Then for every $b_i$ one type decision is created:
>|ID|Question|Type|Range|Cardinality|Constraint/Rule|Visible/relevant if  
>|  --------  |  -------  |  -------  |  -------  |  -------  |  -------  |  -------  | 
>|$b_1$|What $b_1$?|$type(b_1)$|||$rules(b_1)$|$visibility(b_1)$  
>|$b_2$|What $b_2$?|$type(b_2)$|||$rules(b_2)$|$visibility(b_2)$  
>|...|...|...|||...|...
>|$b_m$|What $b_m$?|$type(b_m)$|||$rules(b_m)$|$visibility(b_m)$  

> ### Rule 1.1.5: Mandatory Group (roundtrip)
> Let $G$ be a mandatory group.\
> Let $a_1$, $a_2$, ..., $a_n$ be  boolean features and children of $G$.\
> Let $b_1$, $b_2$, ..., $b_m$ be non-boolean features (e.g., string features) and children of $G$.\
> Then for every $a_i$ one enumeration decision and for every $b_i$ one type decision is created:
>|ID|Question|Type|Range|Cardinality|Constraint/Rule|Visible/relevant if  
>|  --------  |  -------  |  -------  |  -------  |  -------  |  -------  |  -------  | 
>|$a_1$\#|Which a1?|Enumeration|$a_1$|1 : 1|$rules(a_1)$|$visibility(a_1)$
>|$a_2$\#|Which a2?|Enumeration|$a_2$|1 : 1|$rules(a_2)$|$visibility(a_2)$
>|...|...|...|...|...|...|...
>|$a_n$\#|Which a3?|Enumeration|$a_n$|1 : 1|$rules(a_n)$|$visibility(a_n)$
>|$b_1$|What $b_1$?|$type(b_1)$|||$rules(b_1)$|$visibility(b_1)$  
>|$b_2$|What $b_2$?|$type(b_2)$|||$rules(b_2)$|$visibility(b_2)$  
>|...|...|...|||...|...
>|$b_m$|What $b_m$?|$type(b_m)$|||$rules(b_m)$|$visibility(b_m)$ 

> ### Rule 1.1.6: Group with Cardinality
> Let $G$ be a group with the cardinality $[min..max]$, e.g., $[0..2]$.\
> Then the same decisions are created as for an or group (rule 1.1.3), but the enumeration decision has the cardinality $min : max$.\
> When $max$ is higher than the number of features in $G$ (e.g., $[1..5]$ with three features), then the number of features is used.

> ### Rule 1.1.7: Names
> UVL allows nearly all characters in the name of a feature, but the id of a decision can only have letters, digits, spaces, and `_`, `*`, `#`, `+`, `-`.\
> Let $a$ be a feature with a name that is not possible as an id, e.g., `LHS/RHS`.\
> Then every character that is not possible becomes `_` in the id. Names with a special meaning, e.g., `42`, `true` or `if`, get a `_` at the beginning.\
> When another feature already has this name, then a `*` is added. The question always has the original name:
>|ID|Question|Type|Range|Cardinality|Constraint/Rule|Visible/relevant if  
>|  --------  |  -------  |  -------  |  -------  |  -------  |  -------  |  -------  |
>|LHS_RHS|LHS/RHS?|Boolean|false \| true|||true
>
> The value of an enumeration decision can have all characters. In conditions and rules it is written in quotes, e.g., `Engine.'1/2'`.\
> The same is done for the names of attributes (rule 1.4.1).

> ### Rule 1.2.1 Visibility (one way)
> Let $a$ be a feature.\
> Then $visibility(a)$ resolves to the first non-mandatory parent of $a$.\
> If there is no non-mandatory parent, then $visibility(a)$ resolves to $true$.\
> E.g., consider this feature model:
> ````
> features  
>     a  
>         optional  
>             b  
>                 mandatory  
>                     c  
>                         optional  
>                             d
> ````
> Then the decision model looks like this:
>|ID|Question|Type|Range|Cardinality|Constraint/Rule|Visible/relevant if  
>|  --------  |  -------  |  -------  |  -------  |  -------  |  -------  |  -------  | 
>|b|b?|Boolean|false \| true|||true  
>|d|d?|Boolean|false \| true|||b

>### Rule 1.2.1 Visibility (roundtrip)
> Let $a$ be a feature.\
> Then $visibility(a)$ resolves to the parent of $a$.\
> If there is no parent, then $visibility(a)$ resolves to $true$.\
> E.g., consider this feature model:
> ````
> features  
>     a  
>         optional  
>             b  
>                 mandatory  
>                     c  
>                         optional  
>                             d
> ````
> Then the decision model looks like this:
>|ID|Question|Type|Range|Cardinality|Constraint/Rule|Visible/relevant if  
>|  --------  |  -------  |  -------  |  -------  |  -------  |  -------  |  -------  | 
>|a#|Which a?|Enumeration|a|1 : 1||true  
>|b|b?|Boolean|false \| true|||a#.a  
>|c#|Which c?|Enumeration|c|1 : 1||b  
>|d|d?|Boolean|false \| true|||c#.c

> ### Rule 1.2.2 Visibility below a Number or String
> Let $a$ be a non-boolean feature that is optional or mandatory.\
> Let $b$ be a feature with $visibility(b)$ that resolves to $a$.\
> A number or string is not a condition. Therefore, $visibility(b)$ is `isTaken(a)`, which is true when $a$ is selected.

> ### Rule 1.3.1 And Constraint
> Let $C$ be a contraint.\
> When $C$ has an $\\&$ as the top element, then split $C$ and create the two constraints $C_1$ and $C_2$.\
> E.g., consider the constraint $A\\&!B$. It will be split up into $A$ and $!B$.

> ### Rule 1.3.2 Literal Constraint of Optional Feature
> Let $C$ be a contraint.\
> When $C$ is a literal that corresponds to an optional feature $a$, then a single rule is created:
> ````
> if (true) {a = true;}
> ````
> The rule will be stored in $rules(a)$.

> ### Rule 1.3.3  Literal Constraint of Alternative or OR Feature
> Let $C$ be a contraint.\
> When $C$ is a literal that corresponds to an alternative or an or feature $a$, and $p$ is the parent feature of $a$, then a single rule is created:
> ````
> if (true) {p = a;}
> ````
> The rule will be stored in $rules(a)$.

> ### Rule 1.3.4  Literal Constraint of Mandatory Feature
> Let $C$ be a contraint.\
> When $C$ is a literal that corresponds to a mandatory feature $a$, and $p$ is the first non-mandtory parent feature of $a$, then $a$ is replaced with $p$.\
> When there is no non-mandatory parent, then $C$ is replaced with $true$.

> ### Rule 1.3.5 Complex Contraint
> Let $C$ be a contraint.\
> When $C$ is not a literal and has no $\\&$ as root, then $C$ is converted into DNF.
> 
> Let $n$ be the number of conjunctions ($n⩾2$, because $C$ is not a literal and has no $\\&$ as root).\
> Let $m_i$ be the number of literals in the $i$-th conjunction.\
> Let $x_{ij}$ be the $j$-th literal in th $i$-th conjunction.
> 
> Then the DNF has the form:\
> $\bigvee_{0<i⩽n} \bigwedge_{0<j⩽m_i} (\neg) x_{ij}$
> 
> One implication constraint will be generated from the DNF, where the first $n-1$ conjunctions create the predicate and the last conjunction creates the conclusion.
> 
> The implication constraint has the form:\
> $\neg(\bigvee_{0<i⩽n-1} \bigwedge_{0<j⩽m_i} (\neg) x_{ij})→ (\bigwedge_{0<j⩽m_n} (\neg) x_{nj})$
> 
> This implication constraint will then be converted into a rule and stored in $rules(x_{n1})$.
> 
> E.g., consider the following feature model:
> ````
> features  
>    root  
>        alternative  
>            A  
>            B  
>            C  
>            D  
>        optional  
>            E  
>            F  
>            G  
>            H  
> 
> constraints  
>    (A & B & (C|D)) => ((D | C) & (G & H))
> ````
> The DNF of the given constraint is $(!A) | (!C \\& !D) |(D \\& G \\& H) | (C \\& G \\& H) | (!B)$.\
> And the implication constraint is $\neg((!A) | (!C \\& !D) | (D \\& G \\& H) | (C \\& G \\& H)) => (!B)$.\
> From the predicate an action is created. In this case:
> ````
> {disAllow(root.B);}
> ````
> From the conclusion a condition is created. In this case:
> ````
> (!(((!root.A || (!root.C && !root.D)) || ((root.D && G) && H)) || ((root.C && G) && H)))
> ````
> The rule is then given to $rules(B)$.
> 
> The complete decision model would look like this:
> |ID|Question|Type|Range|Cardinality|Constraint/Rule|Visible/relevant if  
>|  --------  |  -------  |  -------  |  -------  |  -------  |  -------  |  -------  | 
>|E|E?|Boolean|false \| true|||true  
>|F|F?|Boolean|false \| true|||true  
>|G|G?|Boolean|false \| true|||true  
>|H|H?|Boolean|false \| true|||true  
>|root|Which root?|Enumeration|A \| B \| C \| D|1:1|"if (!(((!root.A \|\| (!root.C && !root.D)) \|\| ((root.D && G) && H)) \|\| ((root.C && G) && H))) {disAllow(root.B);}"|true

> The DNF can be exponentially larger than $C$. Therefore, $C$ is split into several constraints before, if their DNFs are smaller together. E.g., $A => (B | C) \\& (D | E) \\& (F | G) \\& (H | I)$ has a DNF with 17 conjunctions. It becomes $A => B | C$, $A => D | E$, $A => F | G$ and $A => H | I$ with 3 conjunctions each.

> ### Rule 1.3.6 Parents and Place of a Rule
> A rule can set a decision that is not visible. Therefore, a rule that selects a feature also selects all non-mandatory features above it, except those that are directly in its condition.\
> A rule only has an effect if its decision is taken. Therefore, it is stored at the decisions of the rules 1.3.2 to 1.3.5 that are always taken when its condition is true. If there is none, then it is stored at the first decision that is.\
> E.g., consider this feature model:
> ````
> features  
>     Car  
>         optional  
>             Sport  
>             Radio  
>                 optional  
>                     Bluetooth  
>
> constraints  
>     Sport => Bluetooth
> ````
> Then the decision model looks like this:
>|ID|Question|Type|Range|Cardinality|Constraint/Rule|Visible/relevant if  
>|  --------  |  -------  |  -------  |  -------  |  -------  |  -------  |  -------  | 
>|Bluetooth|Bluetooth?|Boolean|false \| true|||Radio  
>|Radio|Radio?|Boolean|false \| true|||true  
>|Sport|Sport?|Boolean|false \| true||"if (Sport) {Bluetooth = true;Radio = true;}"|true

> ### Rule 1.3.7 Selected Numbers and Strings
> Let $C$ be a constraint that contains the non-boolean feature $a$ as a literal.\
> Then the decision is used that asks if $a$ is selected:
> - When $a$ is optional, then it is the decision $aCheck$, e.g., `if (aCheck) {b = true;}`.
> - When $a$ is in an alternative or or group, or in a group with a cardinality, with the parent $p$, then it is the value `p.a`.
> - When $a$ is mandatory, then rule 1.3.4 is used.

> ### Rule 1.3.8 Comparisons
> Let $C$ be a constraint that contains a comparison, e.g., $A => N > 5$.\
> DOPLER cannot use a comparison as an action. Therefore, the complete constraint becomes the condition, and the actions contradict each other. So the condition can never be true:
> ````
> if (!(!A || (N > 5.0))) {A = true;A = false;}
> ````
> The condition has the same structure as the constraint. No DNF is needed.\
> A string is written in quotes, e.g., `(T = 'a b')`, and `len(T) == 0` becomes `(T = '')`. If $N$ is in a group, then the name of its decision is used, e.g., `N*`.\
> The contradiction uses a boolean or double decision. If there is none, it uses an enumeration decision, e.g., `{D = x;disAllow(D.x);}`.\
> A number that is not selected is 0, and a string is empty. The same is true for the attributes of a feature. The value of an attribute is known, so there is one part for each case. E.g., when $A$ has the attribute `price` with the value 5, then $A.price > N$ is converted into:
> ````
> if (!((A && (5.0 > N)) || (!A && (0.0 > N)))) {A = true;A = false;}
> ````

> ### Rule 1.4.1 Attribute Decision (roundtrip)
> Let $f$ be a feature.\
> Let $f$ have an attribute $a$ with the name $name(a)$, the value $value(a)$ and the type $type(value(a))$.
> 
> Depending on $type(value(a))$ a string, double or boolean decision is created:
> |ID|Question|Type|Range|Cardinality|Constraint/Rule|Visible/relevant if  
> |  --------  |  -------  |  -------  |  -------  |  -------  |  -------  |  -------  | 
> |a#name(a)#Attribute|$name(a)$?|Boolean|false \| true|||false  
> |a#name(a)#Attribute|How much $name(a)$?|Double||||false  
> |a#name(a)#Attribute|What $name(a)$?|String||||false
> 
>Because the Dopler decision model does not support integer values, integer attributes create double decisions.

> ### Rule 1.4.2 Attribute Rule (roundtrip)
> Let $f$ be a feature.\
> Let $g$ be the parent group of $f$.\
> Let $p$ be the parent feature of $g$.\
> Let $f$ have an attribute $a$ with the name $name(a)$ and the value $value(a)$.\
> Then one rule will be created and put into $rules(f)$.\
> Depending on $g$ the created rule looks different.
> 
> $g$ is optional:
> ````
> if (a) {a#name(a)#Attribute = value(a);}
> ````
> 
> $g$ is or, alternative or mandatory:
> ````
> if (p.a) {a#name(a)#Attribute = value(a);}
> ````

> ### Rule 1.5.1 Restoring the original (roundtrip)
> Let $m$ be a feature model with metadata (see rule 2.6.1).\
> The original decision model is created from the metadata, and transformed to UVL again. The result is compared with $m$:
> - When they are the same, then $m$ was not changed, and the original decision model is the result, with all questions, rules and the order of the decisions.
> - When they are different, then $m$ was changed. It is transformed with the other rules, as if there were no metadata. The configurations are those of the changed model. The questions are lost, and a warning is logged.
>
> The order of features, groups, attributes and constraints does not matter, and parentheses that are not needed do not matter either.\
> The metadata can be changed too, as long as they fit to $m$, e.g., another `doplerQuestion`.\
> Decisions for attributes (rule 1.4.1) have no metadata. They are created again, so their order can be different.\
> With one way, the metadata are ignored.

---

### Transformation from Dopler decision model to UVL feature model
The transformation from Dopler to UVL is a three-step process:
1. The feature model tree is created from the decisions and their visibilities
2. The feature model tree is beautified
3. Rules are converted into constraints and added to the feature model

The rules for the transformations are the following:
> ### Rule 2.1.1 Insert Standard Root
> A feature with the name "STANDARD_MODEL_NAME" is always created and used as the root of the feature model.\
> The minimum feature model is therefore:
> ````
> features  
>     STANDARD_MODEL_NAME
> ````

> ### Rule 2.1.2 Boolean Decision
> Let $d$ be a boolean decision.\
> Then one optional group $g$ is created with one child feature $d$.\
> The parent of $g$ is $parent(d)$.\
> The subtree would look like this:
> ````
> parent(d)
>     optional
>         d
> ````

> ### Rule 2.1.3 Enumeration Decision
> Let $d$ be an enumeration decision.\
> Let $a_1$, $a_2$, ..., $a_n$ be the range of $d$.\
> Let $min$ and $max$ be the minimal and maximal cardinality of $d$.\
> Then one group $g$ is created with the child features $a_1$, $a_2$, ..., $a_n$:
> - When $min=1$ and $max=1$, then $g$ is an alternative group.
> - When $min=1$ and $max=n$, then $g$ is an or group.
> - In all other cases, $g$ is a group with the cardinality $[min..max]$, e.g., $[0..2]$.
>
> The parent of $g$ is $parent(d)$.\
> The subtree would look like this:
> ````
> parent(d)
>     alternative/or/[min..max]
>         a_1
>         a_2
>         ...
>         a_n
> ````

> ### Rule 2.1.4 Double Decision
> Let $d$ be a double decision.\
> Then one mandatory group $g$ is created with one child feature $d$ of the type real.\
> The parent of $g$ is $parent(d)$.\
> The subtree would look like this:
> ````
> parent(d)
>     mandatory
>         Real d
> ````

> ### Rule 2.1.5 String Decision
> Let $d$ be a string decision.\
> Then one mandatory group $g$ is created with one child feature $d$ of the type string.\
> The parent of $g$ is $parent(d)$.\
> The subtree would look like this:
> ````
> parent(d)
>     mandatory
>         String d
> ````

> ### Rule 2.1.6 Original Names (roundtrip)
> Let $d$ be a decision with an id that was created with rule 1.1.7, e.g., `LHS_RHS`.\
> Then its feature gets the original name from the question, e.g., `LHS/RHS`, if no other feature has this name.\
> With one way, and with all other questions, the id is the name of the feature.

> ### Rule 2.1.7 Values with the same Name
> In a decision model, several decisions can have a value with the same name, or a value can have the name of a decision. In UVL, every feature needs its own name.\
> Let $a$ be a value of the enumeration decision $d$.\
> When another feature would have the same name, then the feature of $a$ gets the name $d\#a$. All other values keep their name.\
> With one way, enumeration decisions do not become features, so a value can have the name of an enumeration decision.\
> E.g., the decision model:
> |ID|Question|Type|Range|Cardinality|Constraint/Rule|Visible/relevant if  
> |  --------  |  -------  |  -------  |  -------  |  -------  |  -------  |  -------  | 
> |Payment|Which payment?|Enumeration|Card \| None|1:1||true
> |Delivery|Which delivery?|Enumeration|Post \| None|1:1||true
> |Reason|Reason?|Boolean|true \| false|||Payment.None
> 
> is converted into:
> ````
> features  
>     STANDARD_MODEL_NAME  
>         alternative  
>             "Delivery#None"  
>             Post  
>         alternative  
>             Card  
>             "Payment#None"  
>                 optional  
>                     Reason
> ````
>
> The visibilities, conditions and actions use the new name too.\
> UVL needs quotes for names with a `#`, all other names stay without quotes. The character is defined in the constant `ValueNames.DELIMITER`.

> ### Rule 2.2.1 Visibility is $true$
> Let $d$ be a decision.\
> Let $v$ be the visibility of $d$.\
> When $v$ is $true$, then $parent(d)$ resolves to the root of the feature model.\
> E.g., the decision model:
> |ID|Question|Type|Range|Cardinality|Constraint/Rule|Visible/relevant if  
> |  --------  |  -------  |  -------  |  -------  |  -------  |  -------  |  -------  | 
> |D|D?|Boolean|true \| false|||true
> F|Which F?|Enumeration|A \| B \| C|1:1||true
> 
> is converted into:
> ````
>features  
>        STANDARD_MODEL_NAME  
>                alternative  
>                        A
>                        B
>                        C
>                optional  
>                        D
> ````

> ### Rule 2.2.2 Visibility is Value of Enumeration Decision
> Let $d$ be a decision.\
> Let $e$ be an enumreation decision.\
> Let $a$ be part of the range of $e$.\
> Let $v$ be the visibility of $d$.\
> When $v$ has the form $e.a$, then $parent(d)$ resolves to $a$.\
> E.g., the decision model:
> |ID|Question|Type|Range|Cardinality|Constraint/Rule|Visible/relevant if  
> |  --------  |  -------  |  -------  |  -------  |  -------  |  -------  |  -------  | 
> |D|D?|Boolean|true \| false|||F.A  
> |F|Which F?|Enumeration|A \| B \| C|1:1||true
> 
> is converted into:
> ````
> features  
>     STANDARD_MODEL_NAME  
>         alternative  
>             A  
>                 optional  
>                     D  
>             B  
>             C
> ````

> ### Rule 2.2.3 Visibility is Non-Enumeration Decision
> Let $d$ be a decision.\
> Let $e$ be a non-enumeration decision.\
> Let $v$ be the visibility of $d$.\
> When $v$ has the form $e$, then $parent(d)$ resolves to $e$. The same is true for $isTaken(e)$ when $e$ is a double or string decision.\
> E.g., the decision model:
> |ID|Question|Type|Range|Cardinality|Constraint/Rule|Visible/relevant if  
> |  --------  |  -------  |  -------  |  -------  |  -------  |  -------  |  -------  | 
> |D|D?|Boolean|true \| false|||true  
> |F|Which F?|Enumeration|A \| B \| C|1:1||D
> 
> is converted into:
> ````
> features  
>     STANDARD_MODEL_NAME  
>         optional  
>              D  
>                   alternative  
>                       A  
>                       B  
>                       C
> ````

> ### Rule 2.2.4 All other Visibilities
> Let $d$ be a decision.\
> Let $v$ be the visibility of $d$.\
> When none of the rules 2.2.1 to 2.2.3 fits, e.g., $v$ is $!A$, $A = false$, $A \\&\\& B$, $isTaken(A)$ with a boolean or enumeration decision $A$, or $false$, then $parent(d)$ resolves to the root, and there is a constraint.\
> In a decision model, a decision is taken if it is visible, or if a rule sets it.\
> Let $r_1$, ..., $r_n$ be the conditions of the rules that set $d$. Let $T$ be $transformed(v) | transformed(r_1) | ... | transformed(r_n)$ (see rule 2.4.2).
> - When $d$ is a boolean decision, then the constraint is $d => T$. The feature can stay unselected, because the answer can also be $false$.
> - In all other cases, the feature of $d$ is optional, and the constraint is $d <=> T$. An enumeration decision has this feature with both strategies.
> - When $T$ is always $true$, then there is no constraint. When it is always $false$, then the constraint is $!d$.
>
> E.g., the decision model:
> |ID|Question|Type|Range|Cardinality|Constraint/Rule|Visible/relevant if  
> |  --------  |  -------  |  -------  |  -------  |  -------  |  -------  |  -------  | 
> |Radio|Radio?|Boolean|true \| false||"if (Radio) {Display = Big;}"|true
> |Phone|Phone?|Boolean|true \| false|||!Radio
> |Display|Which display?|Enumeration|Small \| Big|1:1||Phone && !Radio
> 
> is converted into:
> ````
> features  
>     STANDARD_MODEL_NAME  
>         optional  
>             Display  
>                 alternative  
>                     Big  
>                     Small  
>             Phone  
>             Radio  
>
> constraints  
>     Display <=> ((Phone & !Radio) | Radio)  
>     Phone => !Radio  
>     Radio => Big
> ````
>
> The own rules of $d$ only allow that it is taken, they do not require it: they are only part of $d => T$.

> ### Rule 2.2.5 Rules that set a Decision that is not visible
> Let $d$ be a decision with a visibility of the rules 2.2.2 or 2.2.3.\
> When a rule can select $d$ while it is not visible, then $parent(d)$ is the root, and there is a constraint as in rule 2.2.4.\
> E.g., the decision model:
> |ID|Question|Type|Range|Cardinality|Constraint/Rule|Visible/relevant if  
> |  --------  |  -------  |  -------  |  -------  |  -------  |  -------  |  -------  | 
> |Sport|Sport?|Boolean|true \| false||"if (Sport) {Bluetooth = true;}"|true
> |Radio|Radio?|Boolean|true \| false|||true
> |Bluetooth|Bluetooth?|Boolean|true \| false|||Radio
> 
> is converted into:
> ````
> features  
>     STANDARD_MODEL_NAME  
>         optional  
>             Bluetooth  
>             Radio  
>             Sport
>
> constraints  
>     Bluetooth => (Radio | Sport)  
>     Sport => Bluetooth
> ````
>
> With the rule `if (Sport) {Bluetooth = true;Radio = true;}`, `Bluetooth` stays below `Radio`, and the constraint is `Sport => Bluetooth`.

> ### Rule 2.3.1 Combine Optional and Mandatory Groups
> Let $g_1$, $g_2$, ..., $g_n$ be all optional or all mandatory groups.\
> When $g_1$, $g_2$, ..., $g_n$ share the same parent feature, then the groups are all combined into one group $g$.\
> $g$ has all children of $g_1$, $g_2$, ..., $g_n$.\
> E.g., the model:
> ````
>features  
>    root
>        mandatory  
>            X
>        mandatory  
>            Y 
>        optional  
>            A  
>        optional  
>            B  
>        optional  
>            C
> ```` 
> will be converted into:
> ````
>features  
>    root
>        mandatory  
>            X
>            Y 
>        optional  
>            A  
>            B  
>            C
> ````

> ### Rule 2.3.2 Replace single Alternative Group with Mandatory Group (one way)
> Let $g$ be an alternative group.\
> When $g$ only has one child, then $g$ is replaced with the mandatory group $g'$\
> E.g., the model:
> ````
>features  
>    Sandwich  
>        alternative  
>            Bread
> ```` 
> will be converted into:
> ````
>features  
>    Sandwich  
>        mandatory
>            Bread
> ````

> ### Rule 2.3.3 Simplify Type Feature (one way)
> Let $f$ be a feature.\
> When $f$ has a single child group $g$, $g$ is mandatory and $g$ has a single type feature $t$ then replace $f$ with $t$.\
> E.g., the model:
> ````
> features  
>    root
>        optional
>            Plane
>                mandatory  
>                    String Name
> ```` 
> will be converted into:
> ````
> features  
>    root
>        optional
>            String Name
> ````

> ### Rule 2.3.4 Remove Standard Root
> The standard root $r$ of the model is removed, when $r$ has one child group $g$, $g$ is mandatory and $g$ has only one child feature.\
> E.g., the model:
> ````
> features  
>     STANDARD_MODEL_NAME  
>         mandatory  
>             A
>                 or
>                     B
>                     C
>                 optional
>                     D
>                     E
> ```` 
> will be converted into:
> ````
> features  
>     A
>         or
>             B
>             C
>         optional
>             D
>             E
> ````
>
> In all other cases $r$ stays, because the root of a feature model is always selected.\
> E.g., a decision model that only has the boolean decision $Radio$ becomes:
> ````
> features  
>     STANDARD_MODEL_NAME  
>         optional  
>             Radio
> ````

> ### Rule 2.4.1 Handle Action
> Let $A$ be an action.\
> $A$ can have one of three forms:
> 1. enumeration enforce: $d = a_i$, where $d$ is an enumeration decision with the value $a_i$
> 2. disallow - $disallow(d.a_i)$, where $d$ is an enumeration decision with the value $a_i$
> 3. boolean enforce: $d = true$, where $d$ is a boolean decision
> 4. boolean enforce: $d = false$, where $d$ is a boolean decision
> 
> Independent of the concrete from, exactly one constraint will be generated for every action:
> 1. $d = a_i$ becomes $a_1$
> 2. $disallow(d.a_i)$ becomes $!a_i$
> 3. $d = true$ becomes $d$
> 4. $d = false$ becomes $!d$

> ### Rule 2.4.2 Handle Condition
> Let $C$ be a condition.\
> Then one constraint will be generated from $C$ in the feature model.
> Let $transformed(C)$ be this constraint.\
> The pattern matching rules for the transformation are the following:
> 1. $C$ is $getValue(d) = true$ or only $d$, where $d$ is a boolean decision, then return $d$ 
> 2. $C$ is $getValue(d) = false$, where $d$ is a boolean decision, then return $!d$ 
> 3. $C$ is $getValue(d) = a_i$, where $d$ is an enumeration decision and $a_i$  one of its values, then return $a_i$ 
> 4. $C$ is $true$, then return nothing
> 5. $C$ is $false$, then there is no constraint for the rule
> 4. $C$ is $!C'$, where $C'$ is another constraint, then return $!transformed(C')$ 
> 5. $C$ is $C_1\\&\\&C_2$, where $C_1$ and $C_2$ are constraints, then return $transformed(C_1) \\& transformed(C_2)$ 
> 6. $C$ is $C_1||C_2$, where $C_1$ and $C_2$ are constraints, then return $transformed(C_1) | transformed(C_2)$ 
> 7. $C$ is $C_1 = C_2$ or $C_1$^$C_2$ with two conditions, then return $transformed(C_1) <=> transformed(C_2)$ or its negation
> 8. $C$ is $isTaken(d)$, then return the reasons $T$ of rule 2.2.4, or the feature of $d$ if $d$ is not a boolean decision and has one
>
> E.g., the condition:
> ````
> !getValue(z) = a || (getValue(y) = false && getValue(x)=true)
> ````
> is transformed to:
> ````
> !a|(y & x)
> ````


> ### Rule 2.4.6 Complete Rule
> Let $R$ be a rule in the Dopler decision model.\
> $R$ has exactly one condition $C$ and the actions $A_1$, $A_2$, ..., $A_n$.\
> Let $C'$ be the transformed condtion. \
> Let $A_1'$, $A_2'$, ..., $A_n'$ be the transformed actions.\
> Then one implication constraint $C'=>A_1' \\& A_2' \\& ...\\& A_n'$ will be created and added to the feature model.\
> E.g., the rule:
> ````
> if ((getValue(Human) = SoftwareEngineer)) {disallow(Hobby.Sports);Hobby = Programming;IsSuperCool = true;}
> ````
> is transformed to
> ````
> SoftwareEngineer => !Sports & Programming & IsSuperCool
> ````

> ### Rule 2.4.7 Decision of a Rule
> Let $R$ be a rule of the decision $d$, and $C'$ its transformed condition.\
> When the tree does not already guarantee that $d$ is taken if $C'$ is true, then $C'$ becomes $T \\& C'$, where $T$ are the reasons of $d$ in rule 2.2.4.\
> E.g., `if (true) {Radio = true;}` at a decision with the visibility `!Phone` is transformed to `!Phone => Radio`.\
> An action that sets a feature above another selected feature is left out, because the tree already guarantees it.

> ### Rule 2.4.8 Numbers and Strings
> Comparisons of numbers and strings in rules and visibilities become UVL comparisons: `>`, `<`, `>=`, `<=` and `==`.\
> In a decision model, a number that is not taken is $0$, and a string is empty. UVL does not say what the value of an unselected feature is. Therefore, when the feature $n$ is not always selected, then $n > c$ becomes
> - $n \\& n > c$ when $0 > c$ is false
> - $(n \\& n > c) | !n$ when $0 > c$ is true
>
> The same is done for the other operators and for strings. An empty string is written as `len(t) == 0`.
> - An action $n = c$ becomes $n == c$, and $n \\& n == c$ when $n$ is not always selected.
> - A range $a - b$ of $n$ becomes the constraint $n >= a \\& n <= b$, and $n => (n >= a \\& n <= b)$ when $n$ is not always selected.
> - Several ranges are combined with `|`, and a single value becomes `==`. E.g., `0 - 2 | 5` becomes $(n >= 0 \\& n <= 2) | n == 5$. The limits can be negative, e.g., `-5 - -2`.
> - A rule that sets two different values for the same boolean, number or string decision says that its condition must be false.
> - An action `allow` has no effect.
>
> E.g., the decision model:
> |ID|Question|Type|Range|Cardinality|Constraint/Rule|Visible/relevant if  
> |  --------  |  -------  |  -------  |  -------  |  -------  |  -------  |  -------  | 
> |Limit|How much?|Double|0 - 100||"if (Limit > 50) {Insurance = true;}"|true
> |Insurance|Insurance?|Boolean|true \| false|||true
> |Name|What name?|String||||Insurance
> |Discount|Discount?|Boolean|true \| false|||Name = 'KIT'
> 
> is converted into:
> ````
> features  
>     STANDARD_MODEL_NAME  
>         mandatory  
>             Real Limit  
>         optional  
>             Discount  
>             String Name  
>
> constraints  
>     Discount => (Name & Name == 'KIT')  
>     Limit > 50 => Name  
>     Limit >= 0 & Limit <= 100
> ````
>
> With one way, `Name` also stands for `Insurance`, because it is selected exactly when `Insurance` is selected (see rule 2.3.3).

> ### Rule 2.5.1 Attributes
> This rule is the inverse of the rules 1.4.1 and 1.4.2.\
> Let $D$ be a decision.\
> When the name of $D$ matches the regex `.+#.+#Attribute` and the visibility is $false$, then the decision is used to create an attribute.\
> The name of $D$ is split at the last two `#`, because the name of a feature can also contain a `#`. The first region is the name of the feature $f$, that gets the attribute $a$. The second region is the name of the attribute $a$.\
> According to rule 1.4.2 there should be a rule at the decision with the name of $f$ that contains the value of $a$.\
> We can just search for this rule and extract the value of $a$.\
> With the value of $a$ and the name of $a$, we can create the attribute and add it to the target feature $f$.\
> E.g., the model:
> |ID|Question|Type|Range|Cardinality|Constraint/Rule|Visible/relevant if  
> |  --------  |  -------  |  -------  |  -------  |  -------  |  -------  |  -------  |
> |A|A?|Boolean|false \| true||"if (A) {A#key1#Attribute = 'Hello World!';}"|true
> |A#key1#Attribute|What key1?|String||||false
> 
> will be converted into:
> ````
> features
>     A {key1 'Hello World!'}
> ````

> ### Rule 2.6.1 Metadata (roundtrip)
> Let $d$ be a decision and $f$ its feature.\
> With roundtrip, $f$ gets an attribute for each property of $d$, so that the original decision model is known:
> |Attribute|Content|When
> |  --------  |  -------  |  -------  |
> |doplerVisibility|Visibility, e.g., `true` or `getValue(Radio)`|always. It also says that $f$ was created from a decision
> |doplerPosition|Place of $d$ in the decision model, beginning with 1|always. UVL sorts the features by their name
> |doplerId|ID, e.g., `LHS_RHS`|if it is not the name of $f$ (see rule 2.1.6)
> |doplerQuestion|Question|if there is one
> |doplerRange|Range|double decision with a range, enumeration decision
> |doplerCardinality|Cardinality, e.g., `1:2`|enumeration decision
> |doplerRules|All rules|if there are any
>
> The type is known from $f$: with `doplerCardinality` it is an enumeration, `Real` is a double, `String` is a string, and everything else is a boolean decision.\
> The features of values have no metadata, and decisions for attributes are converted with rule 2.5.1.\
> UVL has no single quotes in strings, so `'` is stored as `&apos;`, and `&` as `&amp;`.\
> E.g., the decision model:
> |ID|Question|Type|Range|Cardinality|Constraint/Rule|Visible/relevant if  
> |  --------  |  -------  |  -------  |  -------  |  -------  |  -------  |  -------  |
> |Radio|Do you want a radio?|Boolean|true \| false|||true
> |Color|Which color?|Enumeration|Red \| Blue|1 : 1||Radio
> 
> will be converted into:
> ````
> features
>     STANDARD_MODEL_NAME
>         optional
>             Radio {doplerVisibility 'true', doplerPosition 1, doplerQuestion 'Do you want a radio?'}
>                 mandatory
>                     Color {doplerVisibility 'getValue(Radio)', doplerPosition 2, doplerQuestion 'Which color?', doplerRange 'Red | Blue', doplerCardinality '1:1'}
>                         alternative
>                             Blue
>                             Red
> ````
> The way back is described in rule 1.5.1.

## Contributors

Information about the contributors can be found [here](CONTRIBUTORS.md).
