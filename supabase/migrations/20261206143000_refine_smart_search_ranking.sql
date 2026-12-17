create or replace function public.search_study_documents(
  search_text text,
  result_limit integer default 40
)
returns table (
  document_id uuid,
  document_title text,
  document_description text,
  document_category text,
  academic_year integer,
  semester text,
  module_id uuid,
  module_title text,
  module_code text,
  qualification_title text,
  relevance real
)
language sql
stable
security invoker
set search_path = public, extensions
as $function$
  with input as (
    select lower(regexp_replace(trim(coalesce(search_text, '')), '[^a-zA-Z0-9]+', ' ', 'g')) as clean_query
  ),
  query_tokens as (
    select distinct token
    from input i
    cross join lateral unnest(string_to_array(i.clean_query, ' ')) as t(token)
    where length(token) >= 3
      and token not in ('the','and','for','with','from','into','does','affects','affect','that','this','about','what','where','when','how','why','find','search','please','module','modules','study','studies','material','materials','document','documents','file','files','me','you','your','are','was','were','has','have','had','can','could','would','should','which','who','whose','their','there')
  ),
  synonyms(term, alias) as (
    values
      ('crime','criminology'),('crime','criminal'),('crime','offending'),('crime','victimology'),('crime','policing'),('crime','corrections'),('crime','justice'),
      ('criminology','crime'),('criminology','criminal'),('criminology','offending'),('criminology','victimology'),('criminology','policing'),('criminology','corrections'),
      ('accounting','audit'),('accounting','auditing'),('accounting','finance'),('accounting','financial'),('accounting','bookkeeping'),('accounting','taxation'),('accounting','tax'),
      ('audit','auditing'),('audit','accounting'),('audit','financial'),('audit','assurance'),('auditing','accounting'),('auditing','audit'),('auditing','assurance'),
      ('financial','accounting'),('financial','audit'),('financial','finance'),('statements','accounting'),
      ('tax','taxation'),('taxation','tax'),
      ('education','teaching'),('education','pedagogy'),('education','classroom'),('education','curriculum'),('education','learning'),
      ('teaching','education'),('teaching','pedagogy'),('teaching','classroom'),('teaching','curriculum'),('learner','learning'),('learners','learning'),
      ('law','legal'),('law','legislation'),('law','courts'),('law','justice'),('law','statute'),('legal','law'),('legal','legislation'),('legal','courts'),
      ('corrections','rehabilitation'),('corrections','prison'),('corrections','prisons'),('corrections','offender'),('corrections','reintegration'),
      ('psychology','behaviour'),('psychology','behavior'),('psychology','cognition'),('psychology','mental'),('psychology','development'),
      ('business','management'),('business','commerce'),('business','entrepreneurship'),('business','marketing'),('management','leadership'),('management','organisation'),('management','organization'),
      ('computer','computing'),('computer','digital'),('computer','programming'),('computing','computer'),('computing','software'),('computing','digital'),
      ('communication','language'),('communication','writing'),('communication','media'),
      ('literature','novel'),('literature','poetry'),('literature','reading'),
      ('sociology','society'),('sociology','social'),('sociology','community'),('society','sociology'),('society','social'),('society','community'),
      ('past','previous'),('past','old'),('past','archive'),
      ('exam','examination'),('exam','assessment'),('exam','test'),('exam','eqp'),('exam','question'),
      ('examination','exam'),('examination','test'),('examination','eqp'),('paper','question'),('paper','exam'),('paper','examination'),('paper','eqp'),
      ('eqp','exam'),('eqp','examination'),('eqp','question'),
      ('memo','memorandum'),('memo','marking'),('memo','answer'),('memorandum','memo'),('memorandum','marking'),('memorandum','answer'),('memorandum','solution'),
      ('assignment','task'),('assignment','assessment'),('assignment','tma'),
      ('tutorial','letter'),('tutorial','guide'),('guide','manual'),('guide','tutorial'),
      ('notes','lecture'),('notes','summary'),('notes','revision'),
      ('textbook','prescribed'),('prescribed','textbook'),('book','textbook'),('book','prescribed')
  ),
  phrase_aliases(pattern, alias) as (
    values
      ('financial statements','accounting'),('financial statements','audit'),
      ('crime affects society','criminology'),('crime affects society','sociology'),
      ('criminal behaviour','criminology'),('criminal behavior','criminology'),
      ('law enforcement','policing'),('law enforcement','criminology'),
      ('prison rehabilitation','corrections'),('offender rehabilitation','corrections'),
      ('teaching learners','education'),('how people learn','education'),('how people learn','psychology'),
      ('business management','management'),('computer systems','computing'),
      ('past exam paper','eqp'),('previous exam paper','eqp'),('old exam papers','eqp'),
      ('exam question paper','eqp'),('examination question paper','eqp'),
      ('marking guide','memorandum'),('assignment answers','memo')
  ),
  expanded_terms as (
    select token as term from query_tokens
    union
    select s.alias from synonyms s join query_tokens q on q.token = s.term
    union
    select p.alias from phrase_aliases p cross join input i where i.clean_query like '%' || p.pattern || '%'
  ),
  module_candidates as (
    select
      m.id as document_id,m.title as document_title,coalesce(m.description,'') as document_description,
      'Module match'::text as document_category,m.academic_year,coalesce(m.semester,'') as semester,
      m.id as module_id,m.title as module_title,coalesce(m.code,'') as module_code,
      coalesce(q.title,'') as qualification_title,
      lower(regexp_replace(concat_ws(' ',m.title,m.code,m.description,q.title,q.description),'[^a-zA-Z0-9]+',' ','g')) as searchable_text,
      i.clean_query
    from public.modules m
    join public.qualifications q on q.id=m.qualification_id
    cross join input i
    where m.published=true and q.published=true and length(i.clean_query)>=2
  ),
  module_scored as (
    select c.*,
      (
        case
          when lower(c.module_code)=replace(c.clean_query,' ','') then 150
          when lower(c.module_title)=c.clean_query then 140
          when lower(c.module_code) like '%'||replace(c.clean_query,' ','')||'%' then 125
          when lower(c.module_title) like '%'||c.clean_query||'%' then 115
          when c.searchable_text like '%'||c.clean_query||'%' then 95
          when to_tsvector('simple',c.searchable_text) @@ websearch_to_tsquery('simple',c.clean_query) then 75
          else 0
        end::real
        + greatest(extensions.similarity(lower(c.module_title),c.clean_query),extensions.similarity(lower(c.module_code),replace(c.clean_query,' ','')))*35
        + (select count(*) from expanded_terms e where c.searchable_text like '%'||e.term||'%')*5
      ) as relevance_score,
      (
        lower(c.module_code)=replace(c.clean_query,' ','')
        or lower(c.module_title) like '%'||c.clean_query||'%'
        or c.searchable_text like '%'||c.clean_query||'%'
        or to_tsvector('simple',c.searchable_text) @@ websearch_to_tsquery('simple',c.clean_query)
        or extensions.similarity(lower(c.module_title),c.clean_query)>=0.12
        or extensions.similarity(lower(c.module_code),replace(c.clean_query,' ',''))>=0.20
        or exists(select 1 from expanded_terms e where c.searchable_text like '%'||e.term||'%')
      ) as is_match
    from module_candidates c
  ),
  module_ranked as (
    select s.*,
      row_number() over(partition by s.module_code,s.module_title order by s.relevance_score desc,s.module_id) as duplicate_rank
    from module_scored s
    where s.is_match
  ),
  document_candidates as (
    select
      d.id as document_id,d.title as document_title,coalesce(d.description,'') as document_description,
      coalesce(d.category,'Other Study Materials') as document_category,d.academic_year,
      coalesce(d.semester,'') as semester,m.id as module_id,m.title as module_title,
      coalesce(m.code,'') as module_code,coalesce(q.title,'') as qualification_title,
      lower(regexp_replace(concat_ws(' ',d.title,d.description,d.category,d.academic_year::text,d.semester,m.title,m.code,q.title),'[^a-zA-Z0-9]+',' ','g')) as searchable_text,
      i.clean_query
    from public.documents d
    join public.modules m on m.id=d.module_id
    join public.qualifications q on q.id=m.qualification_id
    cross join input i
    where d.published=true and m.published=true and q.published=true and length(i.clean_query)>=2
  ),
  document_scored as (
    select c.*,
      (
        case
          when c.searchable_text=c.clean_query then 130
          when lower(c.document_title)=c.clean_query then 120
          when lower(c.document_title) like '%'||c.clean_query||'%' then 105
          when lower(c.module_code)=replace(c.clean_query,' ','') then 100
          when c.searchable_text like '%'||c.clean_query||'%' then 90
          when to_tsvector('simple',c.searchable_text) @@ websearch_to_tsquery('simple',c.clean_query) then 70
          else 0
        end::real
        + greatest(extensions.similarity(lower(c.document_title),c.clean_query),extensions.similarity(lower(c.module_title),c.clean_query),extensions.similarity(lower(c.module_code),replace(c.clean_query,' ','')))*30
        + (select count(*) from expanded_terms e where c.searchable_text like '%'||e.term||'%')*4
      ) as relevance_score,
      (
        c.searchable_text like '%'||c.clean_query||'%'
        or to_tsvector('simple',c.searchable_text) @@ websearch_to_tsquery('simple',c.clean_query)
        or extensions.similarity(lower(c.document_title),c.clean_query)>=0.12
        or extensions.similarity(lower(c.module_title),c.clean_query)>=0.16
        or extensions.similarity(lower(c.module_code),replace(c.clean_query,' ',''))>=0.20
        or exists(select 1 from expanded_terms e where c.searchable_text like '%'||e.term||'%')
      ) as is_match
    from document_candidates c
  ),
  combined as (
    select document_id,document_title,document_description,document_category,academic_year,semester,module_id,module_title,module_code,qualification_title,relevance_score
    from module_ranked where duplicate_rank=1
    union all
    select document_id,document_title,document_description,document_category,academic_year,semester,module_id,module_title,module_code,qualification_title,relevance_score
    from document_scored where is_match
  )
  select c.document_id,c.document_title,c.document_description,c.document_category,c.academic_year,c.semester,
    c.module_id,c.module_title,c.module_code,c.qualification_title,c.relevance_score::real
  from combined c
  order by c.relevance_score desc,c.document_title asc
  limit greatest(1,least(coalesce(result_limit,40),100));
$function$;

revoke all on function public.search_study_documents(text,integer) from public;
revoke all on function public.search_study_documents(text,integer) from anon;
grant execute on function public.search_study_documents(text,integer) to authenticated;