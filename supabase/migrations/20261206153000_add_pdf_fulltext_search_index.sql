create schema if not exists private;

create table if not exists private.study_document_text_index (
  source_kind text not null default 'document' check (source_kind in ('document')),
  source_id uuid not null,
  document_id uuid not null references public.documents(id) on delete cascade,
  module_id uuid not null references public.modules(id) on delete cascade,
  file_name text not null,
  content_text text not null default '',
  page_count integer not null default 0,
  extracted_characters integer not null default 0,
  source_size_bytes bigint,
  source_modified_at timestamptz,
  index_status text not null default 'indexed' check (index_status in ('indexed','scanned_no_text','failed')),
  extraction_error text,
  indexed_at timestamptz not null default now(),
  primary key (source_kind, source_id)
);

create index if not exists study_document_text_index_document_idx
  on private.study_document_text_index(document_id);
create index if not exists study_document_text_index_module_idx
  on private.study_document_text_index(module_id);
create index if not exists study_document_text_index_content_fts
  on private.study_document_text_index using gin (to_tsvector('english', content_text));

revoke all on private.study_document_text_index from public, anon, authenticated;
grant usage on schema private to authenticated;

create or replace function private.search_indexed_pdf_content(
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
set search_path = public, private, extensions
as $function$
  with input as (
    select lower(regexp_replace(trim(coalesce(search_text,'')), '[^a-zA-Z0-9]+', ' ', 'g')) as clean_query
  ),
  candidates as (
    select d.id as document_id,d.title as document_title,
      coalesce(d.category,'Study Material') as document_category,
      d.academic_year,coalesce(d.semester,'') as semester,
      m.id as module_id,m.title as module_title,coalesce(m.code,'') as module_code,
      coalesce(q.title,'') as qualification_title,x.content_text,
      i.clean_query,to_tsvector('english',coalesce(x.content_text,'')) as document_vector,
      websearch_to_tsquery('english',i.clean_query) as search_query
    from private.study_document_text_index x
    join public.documents d on d.id=x.document_id and d.published=true
    join public.modules m on m.id=d.module_id and m.published=true
    join public.qualifications q on q.id=m.qualification_id and q.published=true
    cross join input i
    where x.index_status='indexed' and length(i.clean_query)>=2
      and length(coalesce(x.content_text,''))>=40
  ),
  matched as (
    select c.*,ts_rank_cd(c.document_vector,c.search_query) as rank_score,
      greatest(position(c.clean_query in lower(c.content_text)),0) as phrase_position
    from candidates c
    where c.document_vector @@ c.search_query
       or lower(c.content_text) like '%'||c.clean_query||'%'
  )
  select m.document_id,m.document_title,
    'PDF content match: '||case when m.phrase_position>0
      then substring(m.content_text from greatest(1,m.phrase_position-150) for 420)
      else substring(m.content_text from 1 for 420) end,
    m.document_category,m.academic_year,m.semester,m.module_id,m.module_title,
    m.module_code,m.qualification_title,(100+m.rank_score*100)::real
  from matched m
  order by m.rank_score desc,m.document_title asc
  limit greatest(1,least(coalesce(result_limit,20),50));
$function$;

revoke all on function private.search_indexed_pdf_content(text,integer) from public, anon;
grant execute on function private.search_indexed_pdf_content(text,integer) to authenticated;

create or replace function public.search_study_documents(
  search_text text,
  result_limit integer default 40
)
returns table (
  document_id uuid,document_title text,document_description text,document_category text,
  academic_year integer,semester text,module_id uuid,module_title text,module_code text,
  qualification_title text,relevance real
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
    select b.* from public.search_study_documents_base(search_text,least(coalesce(result_limit,40),100)) b
    cross join intent i where not (i.file_query and b.document_category='Module match')
  ),
  drive_results as (
    select * from private.search_drive_file_candidates(search_text,least(coalesce(result_limit,40),40))
  ),
  content_results as (
    select * from private.search_indexed_pdf_content(search_text,least(coalesce(result_limit,40),50))
  ),
  combined as (
    select * from catalogue_results union all select * from drive_results union all select * from content_results
  ),
  ranked as (
    select c.*,row_number() over(partition by c.document_id order by c.relevance desc) as duplicate_rank
    from combined c
  )
  select document_id,document_title,document_description,document_category,academic_year,semester,
    module_id,module_title,module_code,qualification_title,relevance
  from ranked where duplicate_rank=1
  order by relevance desc,document_title asc
  limit greatest(1,least(coalesce(result_limit,40),100));
$function$;

revoke all on function public.search_study_documents(text,integer) from public, anon;
grant execute on function public.search_study_documents(text,integer) to authenticated;