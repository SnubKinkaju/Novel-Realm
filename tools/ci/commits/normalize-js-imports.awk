# The JS and TS side of normalize_imports in commit-checks.sh (P8). Each import or export-from statement is joined
# onto one line, its module specifier blanked and its spacing normalized, and printed as "A<TAB><statement>"; every
# other line is printed as "B<TAB><its number><TAB><line>". The caller sorts the result, so that re-wrapped or
# re-ordered imports compare equal. \047 is a single quote.

function done_stmt() {
  gsub(/["\047][^"\047]*["\047]\)?[ \t;]*(\/[\/*].*)?$/, "\047\047", stmt)
  gsub(/[ \t]+/, " ", stmt)
  gsub(/,? ?\}/, " }", stmt)
  gsub(/\{ ?/, "{ ", stmt)
  sub(/^ /, "", stmt)
  print "A\t" stmt
  stmt = ""
  open = 0
}

{
  line = $0

  if (!open && (line ~ /^[ \t]*import([ \t]|\{|\*|"|\047)/ || line ~ /^[ \t]*export[ \t]+(\*|\{|type[ \t]*\{)/)) {
    open = 1
    stmt = ""
    n = 0
  }

  if (open) {
    stmt = stmt " " line
    n++

    if (line ~ /["\047][^"\047]*["\047]\)?[ \t;]*(\/[\/*].*)?$/ ||
        (stmt !~ /from/ && stmt ~ /^ *export/ && line ~ /\}[ \t;]*$/))
      done_stmt()
    else if (n > 200) {
      print "B\t" stmt
      stmt = ""
      open = 0
    }

    next
  }

  code++
  printf "B\t%09d\t%s\n", code, line
}

END {
  if (open)
    print "B\t" stmt
}
