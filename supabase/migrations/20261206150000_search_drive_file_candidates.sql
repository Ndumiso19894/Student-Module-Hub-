create schema if not exists private;
revoke all on schema private from public, anon;
grant usage on schema private to authenticated;

create or replace function private.search_drive_file_candidates(
  search_text text,
  result_limit integer default 20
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
security definer
set search_path = public, extensions
as $function$
  with input as (
    select lower(regexp_replace(trim(coalesce(search_text,'')),'[^a-zA-Z0-9]+',' ','g')) as clean_query
  ),
  terms as (
    select distinct token as term
    from input i
    cross join lateral unnest(string_to_array(i.clean_query,' ')) as t(token)
    where length(token)>=3
    union
    select unnest(
      case
        when i.clean_query ~ '(exam|examination|paper|eqp)' then array['eqp','exam','examination','previous','old']
        when i.clean_query ~ '(memorandum|memo|marking)' then array['memo','memorandum','marking','answer','solution']
        when i.clean_query ~ '(assignment|task|tma)' then array['assignment','task','tma']
        when i.clean_query ~ '(guide|manual|tutorial)' then array['guide','manual','tutorial','letter']
        else array[]::text[]
      end
    )
    from input i
  ),
  candidates as (
    select
      c.id,
      coalesce(nullif(c.suggested_title,''),c.file_name) as title,
      c.file_name,
      coalesce(c.suggested_category,'Other Study Materials') as category,
      m.id as module_id,
      m.title as module_title,
      coalesce(m.code,'') as module_code,
      coalesce(q.title,'') as qualification_title,
      lower(concat_ws(' ',c.file_name,c.suggested_title,m.title,m.code,q.title)) as searchable_text,
      i.clean_query
    from public.drive_import_candidates c
    join public.modules m on m.id=c.suggested_module_id
    join public.qualifications q on q.id=m.qualification_id
    cross join input i
    where c.status in ('needs_review','pending')
      and c.mime_type='application/pdf'
      and c.suggested_module_id is not null
      and m.published=true and q.published=true
      and length(i.clean_query)>=2
  ),
  scored as (
    select c.*,
      (
        case
          when lower(c.file_name)=c.clean_query or lower(c.title)=c.clean_query then 140
          when c.searchable_text like '%'||c.clean_query||'%' then 110
          when lower(c.module_code)=replace(c.clean_query,' ','') then 100
          when c.file_name ilike '%eqp%' and c.clean_query ~ '(exam|examination|paper)' then 90
          else 0
        end::real
        + extensions.similarity(lower(c.file_name),c.clean_query)*25
        + (select count(*) from terms t where c.searchable_text like '%'||t.term||'%')*5
      ) as score,
      (
        c.searchable_text like '%'||c.clean_query||'%'
        or exists(select 1 from terms t where c.searchable_text like '%'||t.term||'%')
        or extensions.similarity(lower(c.file_name),c.clean_query)>=0.12
      ) as is_match
    from candidates c
  )
  select
    s.id,s.title,'Drive file: '||s.file_name,s.category,null::integer,''::text,
    s.module_id,s.module_title,s.module_code,s.qualification_title,s.score::real
  from scored s
  where s.is_match
  order by s.score desc,s.title asc
  limit greatest(1,least(coalesce(result_limit,20),40));
$function$;

revoke all on function private.search_drive_file_candidates(text,integer) from public, anon;
grant execute on function private.search_drive_file_candidates(text,integer) to authenticated;

alter function public.search_study_documents(text,integer) rename to search_study_documents_base;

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
set search_path = public, private, extensions
as $function$
  with input as (
    select lower(regexp_replace(trim(coalesce(search_text,'')),'[^a-zA-Z0-9]+',' ','g')) as clean_query
  ),
  intent as (
    select clean_query ~ '(^| )(past|previous|old|exam|examination|paper|eqp|assignment|task|memorandum|memo|guide|guides|notes|tutorial|letter|textbook|book|pdf|document|file)( |$)' as file_query
    from input
  ),
  catalogue_results as (
    select b.*
    from public.search_study_documents_base(search_text,least(coalesce(result_limit,40),100)) b
    cross join intent i
    where not (i.file_query and b.document_category='Module match')
  ),
  drive_results as (
    select * from private.search_drive_file_candidates(search_text,least(coalesce(result_limit,40),40))
  ),
  combined as (
    select * from catalogue_results
    union all
    select * from drive_results
  )
  select * from combined
  order by relevance desc,document_title asc
  limit greatest(1,least(coalesce(result_limit,40),100));
$function$;

revoke all on function public.search_study_documents(text,integer) from public, anon;
grant execute on function public.search_study_documents(text,integer) to authenticated;
revoke all on function public.search_study_documents_base(text,integer) from public, anon;
grant execute on function public.search_study_documents_base(text,integer) to authenticated;