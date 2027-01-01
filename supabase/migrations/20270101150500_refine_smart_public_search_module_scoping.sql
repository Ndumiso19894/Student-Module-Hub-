
create or replace function public.search_public_mega_documents(
  search_text text,
  document_type text default '',
  result_limit integer default 100
)
returns table (
  relative_path text, remote_path text, file_size_bytes bigint,
  uploaded_at timestamptz, created_at timestamptz,
  document_category text, relevance real
)
language sql
stable
security definer
set search_path = public, extensions
as $function$
  with input as (
    select lower(regexp_replace(trim(coalesce(search_text, '')), '[^a-zA-Z0-9]+', ' ', 'g')) as clean_query,
           coalesce(document_type, '') as requested_type
  ),
  raw_terms as (
    select distinct token from input i
    cross join lateral unnest(string_to_array(i.clean_query, ' ')) as t(token)
    where length(token) >= 2
      and token not in ('the','and','for','with','from','into','about','what','where','when','how','why','find','search','show','get','need','want','please','me','my','your','you','is','are','was','were','to','of','in','on','a','an','this','that','module','modules','document','documents','file','files','pdf','materials','material')
  ),
  terms as (
    select distinct case
      when token in ('past','previous','old','earlier','recent') then 'exam'
      when token in ('papers','paper','questions','question','eqp') then 'question'
      when token in ('examinations','examination','tests','test') then 'exam'
      when token in ('guides','manual','manuals','learning') then 'guide'
      when token in ('textbok','textbooks','books','book') then 'textbook'
      when token in ('memos','memorandums','memo','solutions','solution','answers','answer','marking') then 'memorandum'
      when token in ('assignments','tma','tasks','task') then 'assignment'
      when token in ('tutorials','letters') then 'tutorial'
      else token end as token
    from raw_terms
  ),
  focused as (
    select i.clean_query,i.requested_type,
      coalesce((select string_agg(t.token,' ' order by t.token) from terms t),i.clean_query) as focus_query,
      nullif(substring(regexp_replace(i.clean_query,' ','','g') from '([a-z]{2,5}[0-9]{3,5})'),'') as module_code
    from input i
  ),
  candidate_ids as (
    select s.id
    from public.telegram_document_storage s cross join focused f
    where s.upload_status='stored' and s.relative_path is not null
      and s.relative_path ~* '\.pdf$' and s.remote_path ~ '^mega([2-9])?:'
      and (f.module_code is null or lower(split_part(s.relative_path,'/',1))=f.module_code)
      and lower(s.relative_path) % f.focus_query
    union
    select s.id
    from public.telegram_document_storage s cross join terms t cross join focused f
    where s.upload_status='stored' and s.relative_path is not null
      and s.relative_path ~* '\.pdf$' and s.remote_path ~ '^mega([2-9])?:'
      and (f.module_code is null or lower(split_part(s.relative_path,'/',1))=f.module_code)
      and (lower(s.relative_path) % t.token or lower(s.relative_path) like '%'||t.token||'%')
    union
    select s.id
    from public.telegram_document_storage s cross join focused f
    where s.upload_status='stored' and s.relative_path is not null
      and s.relative_path ~* '\.pdf$' and s.remote_path ~ '^mega([2-9])?:'
      and (f.module_code is null or lower(split_part(s.relative_path,'/',1))=f.module_code)
      and lower(s.relative_path) like '%'||f.focus_query||'%'
  ),
  candidates as (
    select s.relative_path,s.remote_path,s.file_size_bytes,s.uploaded_at,s.created_at,
      lower(replace(replace(s.relative_path, '_', ' '), '-', ' ')) as searchable_path,
      case
        when lower(s.relative_path) ~ '(^|/)(study guides?|learning guides?)(/|$)|study[ _-]*guide|learning[ _-]*guide' then 'Study Guide'
        when lower(s.relative_path) ~ '(^|/)tutorial letters?(/|$)|tutorial[ _-]*letter' then 'Tutorial Letter'
        when lower(s.relative_path) ~ '(^|/)(textbooks?|prescribed books?)(/|$)|textbook|prescribed[ _-]*text[ _-]*book|text[ _-]*book' then 'Textbook'
        when lower(s.relative_path) ~ '(^|/)assignments?(/|$)|assignment|(^|[^a-z])assmt([^a-z]|$)|(^|[^a-z])tma([^a-z]|$)' then 'Assignment'
        when lower(s.relative_path) ~ '(^|/)(previous question papers?|examination papers?|exams?)(/|$)|examination|(^|[^a-z])exam([^a-z]|$)|question[ _-]*paper|past[ _-]*paper|(^|[^a-z])eqp([^a-z]|$)' then 'Examination'
        when lower(s.relative_path) ~ '(^|/)(memorandums?|solutions?)(/|$)|memorandum|(^|[^a-z])memo([^a-z]|$)|marking[ _-]*guide|solutions?' then 'Memorandum'
        else 'Other'
      end as category,
      f.clean_query,f.focus_query,f.requested_type
    from candidate_ids ids
    join public.telegram_document_storage s on s.id=ids.id
    cross join focused f
  ),
  scored as (
    select c.*,
      (
        greatest(similarity(c.searchable_path,c.focus_query),word_similarity(c.focus_query,c.searchable_path))*55
        + (select count(*) from terms t where c.searchable_path like '%'||t.token||'%'
             or word_similarity(t.token,c.searchable_path)>=0.42)*12
        + case when c.searchable_path like '%'||c.focus_query||'%' then 45 else 0 end
        + case
            when c.category='Examination' and c.focus_query ~ '(exam|examination|question|paper|past|previous|eqp)' then 18
            when c.category='Study Guide' and c.focus_query ~ '(guide|study|manual|learning)' then 18
            when c.category='Textbook' and c.focus_query ~ '(book|textbook|prescribed)' then 18
            when c.category='Memorandum' and c.focus_query ~ '(memo|memorandum|answer|solution|marking)' then 18
            when c.category='Assignment' and c.focus_query ~ '(assignment|task|tma)' then 18
            when c.category='Tutorial Letter' and c.focus_query ~ '(tutorial|letter)' then 18
            else 0 end
      )::real as score
    from candidates c
    where c.requested_type='' or c.category=c.requested_type
  )
  select s.relative_path,s.remote_path,s.file_size_bytes,s.uploaded_at,s.created_at,s.category,s.score
  from scored s
  order by s.score desc,coalesce(s.uploaded_at,s.created_at) desc nulls last,s.relative_path
  limit greatest(1,least(coalesce(result_limit,100),100));
$function$;
